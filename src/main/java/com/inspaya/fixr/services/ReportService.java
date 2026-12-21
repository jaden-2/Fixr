package com.inspaya.fixr.services;

import com.inspaya.fixr.dtos.*;
import com.inspaya.fixr.entities.*;
import com.inspaya.fixr.entities.location.City;
import com.inspaya.fixr.entities.location.Lga;
import com.inspaya.fixr.entities.location.State;
import com.inspaya.fixr.entities.report.*;
import com.inspaya.fixr.enums.ReportVoteType;
import com.inspaya.fixr.enums.EmbeddingTaskEvents;
import com.inspaya.fixr.enums.MediaType;
import com.inspaya.fixr.enums.ReportStatus;
import com.inspaya.fixr.enums.notification.NotificationSourceEntityType;
import com.inspaya.fixr.enums.notification.events.ReportActivityEvent;
import com.inspaya.fixr.exceptions.IllegalOperationException;
import com.inspaya.fixr.mapper.ReportMapper;
import com.inspaya.fixr.configurations.properties.RabbitConfigProperties;
import com.inspaya.fixr.repositories.*;
import com.inspaya.fixr.services.notifications.NotificationService;
import com.inspaya.fixr.services.notifications.NotificationSource;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.locationtech.jts.geom.*;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportService {
    private final ReportRepo repo;
    private final FixrUserRepo fixrUserRepo;
    private final LeaderboardProjectionService leaderboardProjectionService;
    private final ReportCategoryRepo categoryRepo;
    private final ReportCommentRepo commentRepo;
    private final ReportVoteRepo voteRepo;
    private final ReportVoteRevisionRepo voteRevisionRepo;
    private final UserValidityProfileRepo validityProfileRepo;
    private final ValidationOutboxRepo validationOutboxRepo;
    private final VotingAbuseDetectionService abuseDetectionService;
    private final ReportFollowRepo reportFollowRepo;
    private final NotificationService notificationService;

    private final ReportMapper mapper;

    private final LocationService locationService;
    private final RabbitTemplate rabbitTemplate;
    private final RabbitConfigProperties properties;

    private void createReportNotification(FixrUser recipient, ReportActivityEvent event, UUID sourceEntityId){
        createReportNotification(recipient, event, NotificationSourceEntityType.Report, sourceEntityId.toString());
    }

    private void createReportNotification(
            FixrUser recipient, ReportActivityEvent event, NotificationSourceEntityType sourceType, String sourceEntityId) {
        notificationService.createAndSave(recipient, Schedule.forMinutes(1), event, new NotificationSource(
                sourceType, sourceEntityId
        ));
    }

    @Transactional
    public UserReportResponseDto createReport(CreateReportDto reportDto, FixrUser reporter){
        try{
            UUID report_id = UUID.randomUUID();
            Report report = new Report(reportDto, report_id, reporter);

            updateReport(report, reportDto);
            List<String> images = report.getReportMedia().stream()
                    .filter(media-> media.getType() == MediaType.Image)
                    .map(ReportMedia::getUrl).toList();

            List<String> videos = report.getReportMedia().stream()
                    .filter(media-> media.getType() == MediaType.Video)
                    .map(ReportMedia::getUrl).toList();

            EmbeddingTask task = new EmbeddingTask(
                    EmbeddingTaskEvents.EMBEDDING_REQUESTED,
                    UUID.randomUUID(),
                    report.getReportId(),
                    new EmbeddingTaskMedia(images, videos),
                    report.getDescription()
                    );
            report.setIdempotencyKey(reportDto.idempotencyKey());
            // Owner follows report
            report.addFollower(reporter);
            var savedReport = repo.findByIdempotencyKey(reportDto.idempotencyKey()).orElseGet(()->repo.save(report));
            leaderboardProjectionService.enqueue(savedReport.getReporter().getUserId());
            rabbitTemplate.convertAndSend(properties.fixrExchangeName(), properties.requestQueueRk(), task);

            createReportNotification(reporter, ReportActivityEvent.PROCESSING, savedReport.getReportId());
            return mapper.convertToUserReportResponse(savedReport);
        } catch (AmqpException e) {
            log.error("Failed to publish task because {}", e.getLocalizedMessage());
            throw new RuntimeException(e);
        }
    }

    @RabbitListener(queues = "notification")
    @Transactional
    public void handleReportDuplicateDetection(EmbeddingTaskResult result){
        Report report = repo.findById(result.reportId())
                .orElseThrow(()->new EntityNotFoundException("Failed to process report:"+result.reportId()+" because report does not exist"));

        ReportStatus previousStatus = report.getStatus();
        if(result.event() == EmbeddingTaskEvents.EMBEDDING_FAILED)
            report.setStatus(ReportStatus.Published);
        if(result.event() == EmbeddingTaskEvents.EMBEDDING_COMPLETED){
            if(result.candidates()!=null && !result.candidates().isEmpty()){
                report.setStatus(ReportStatus.DuplicateDetected);
            }else report.setStatus(ReportStatus.Published);
        }
        repo.saveAndFlush(report);
        // Notify user

        if (report.getStatus() != previousStatus) {
            switch (report.getStatus()) {
                case Published -> createReportNotification(report.getReporter(), ReportActivityEvent.PUBLISHED, report.getReportId());
                case DuplicateDetected -> createReportNotification(report.getReporter(), ReportActivityEvent.DUPLICATE, report.getReportId());
                default -> { }
            }
        }
    }

    public PagedModel<UserReportResponseDto> getUserSubmittedReports(int page, int pageSize, FixrUser user){
        PageRequest request = PageRequest.of(page, pageSize, Sort.by(Sort.Direction.DESC,"updatedAt"));
        Page<Report> reports = repo.findAllByReporter(user, request);
        System.out.println(reports.getContent().size());
        List<UserReportResponseDto> reportResponseDtos = mapper.convertToUserReportResponses(reports.getContent());
        return new PagedModel<>(new PageImpl<>(reportResponseDtos, reports.getPageable(), reports.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public PagedModel<ReportFeedResponseDto> getPublicUserReports(
            String username, int page, int pageSize, FixrUser viewer) {
        PageRequest request = PageRequest.of(page, pageSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        FixrUser user = fixrUserRepo.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Public profile not found"));
        Page<Report> reports = repo.findAllByReporterAndIsAnonymousFalse(user, request);
        List<ReportFeedResponseDto> responses = mapper.convertToReportFeedResponses(reports.getContent());
        populateVoteSummary(reports.getContent(), responses, viewer);
        return new PagedModel<>(new PageImpl<>(responses, reports.getPageable(), reports.getTotalElements()));
    }

    public @Nullable PagedModel<ReportFeedResponseDto> getReportFeedByBbox(String bbox, String group, PageRequest pageable) {
        if(bbox == null || bbox.isEmpty())
            return null;

        if(group.toLowerCase() != "state" || group.toLowerCase() !="lga")
            group = "state";

        final List<Double> boxCoordinates = Arrays.stream(bbox.split(",")).map(Double::parseDouble).toList();

        if(boxCoordinates.size() < 4)
            throw new IllegalArgumentException("Bounding box contains too fee values");
        GeometryFactory geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);

        Envelope envelope = new Envelope(boxCoordinates.getFirst(), boxCoordinates.get(1),
                boxCoordinates.get(2), boxCoordinates.getLast());
        Geometry box = geometryFactory.toGeometry(envelope);
        pageable = pageable.withSort(Sort.by(group));

        Page<Report> reports = repo.findReportsWithinBox(box, pageable);

        List<ReportFeedResponseDto> responseFeed = mapper.convertToReportFeedResponses(reports.getContent());
        return new PagedModel<>(new PageImpl<>(responseFeed, reports.getPageable(), reports.getTotalElements()));
    }

    public @Nullable UserReportResponseDto getUserSubmittedReport(String reportId, FixrUser user) {
        Report report = repo.findByReportIdAndReporter(reportId, user)
                .orElseThrow(()->new EntityNotFoundException("Report does not belong to user"));
        return mapper.convertToUserReportResponse(report);
    }

    private void updateReport(Report report, CreateReportDto reportDto){
        LocationDto location = reportDto.locationDto();
        State state = locationService.createOrReturnState(location.state());
        Lga lga = locationService.createOrReturnLga(location.lga(), state);
        City city = null;
        if(location.city() != null && StringUtils.hasText(location.city())){
            city = locationService.createOrReturnCity(location.city(), lga);
        }

        ReportCategory category = categoryRepo.createOrReturnReportCategory(reportDto.category());

        GeometryFactory geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);
        Coordinate point = new Coordinate(location.coordinates().longitude(),
                location.coordinates().latitude());
        Point coordinate = geometryFactory.createPoint(point);

        report.setState(state);
        report.setLga(lga);
        report.setCity(city);
        report.setCategory(category);
        report.setCoordinate(coordinate);
        report.getReportEmbedding().setCoordinate(coordinate);
    }


    @Transactional
    public void deleteReport(String reportId, FixrUser user) {
        Report report = repo.findById(UUID.fromString(reportId)).orElseThrow();
        if(report.getReporter().getUserId().equals(user.getUserId())) {
            report.setStatus(ReportStatus.Deleted);
            repo.save(report);
            leaderboardProjectionService.enqueue(user.getUserId());
            createReportNotification(user, ReportActivityEvent.DELETED, report.getReportId());
        }
        else throw new IllegalOperationException("Action is not allowed");
    }


    // Public/feed access
    @Transactional(readOnly = true)
    public ReportFeedResponseDto getReportFeed(String reportId, FixrUser viewer) {
        Report report = findReport(parseId(reportId, "reportId"));
        ReportFeedResponseDto response = mapper.convertToFeed(report);
        populateVoteSummary(List.of(report), List.of(response), viewer);
        return response;
    }

    @Transactional(readOnly = true)
    public void populateVoteSummary(List<Report> reports, List<ReportFeedResponseDto> responses, FixrUser viewer) {

        if (reports.isEmpty()) return;

        List<UUID> reportIds = reports.stream().map(Report::getReportId).toList();
        Map<UUID, ReportFeedResponseDto> responseById = responses.stream().collect(
                Collectors.toMap(ReportFeedResponseDto::getReportId, Function.identity()));

        for (ReportVoteCount count : voteRepo.countVotesByReportIds(reportIds)) {
            ReportFeedResponseDto response = responseById.get(count.getReportId());
            if (response == null) continue;

            if (count.getVoteType() == ReportVoteType.UPVOTE) {
                response.setUpvoteCount(count.getVoteCount());
            } else {
                response.setDownvoteCount(count.getVoteCount());
            }
        }

        if (viewer != null) {
            for (ReportVote vote : voteRepo.findAllByUserUserIdAndReportReportIdIn(
                    viewer.getUserId(), reportIds)) {
                ReportFeedResponseDto response = responseById.get(vote.getReport().getReportId());
                if (response != null) response.setViewerVote(vote.getVoteType());
            }
        }
    }

    @Transactional
    public ReportCommentResponseDto commentOnReport(String reportId, CommentRequest comment, FixrUser author) {
        Report report = findReport(reportId);
        String normalizedContent = comment.content() == null ? "" : comment.content().strip();
        if (normalizedContent.isEmpty() || normalizedContent.length() > 5000) {
            throw new IllegalStateException("Comment must contain 1 to 5000 characters");
        }
        ReportComment newReportComment = new ReportComment(report, author, normalizedContent);
        newReportComment.setIdempotencyKey(comment.idempotencyKey());

        Optional<ReportComment> existingComment = commentRepo.findByIdempotencyKey(comment.idempotencyKey());
        ReportComment reportComment = existingComment.orElseGet(() -> commentRepo.save(newReportComment));
        if (existingComment.isEmpty() && !isReportOwner(author, report)) {
            createReportNotification(report.getReporter(), ReportActivityEvent.COMMENT,
                    NotificationSourceEntityType.Comment, reportComment.getCommentId().toString());
        }
        return toCommentResponse(reportComment);
    }

    @Transactional(readOnly = true)
    public PagedModel<ReportCommentResponseDto> getReportComments(
            String reportId, int pageNumber, int pageSize) {
        UUID reportUUID = parseId(reportId, "reportId");
        findReport(reportUUID);
        PageRequest request = commentPage(pageNumber, pageSize);
        Page<ReportCommentResponseDto> page = commentRepo
                .findAllByReport_ReportId(reportUUID, request)
                .map(this::toCommentResponse);
        return new PagedModel<>(page);
    }

    @Transactional
    public ReportCommentResponseDto editComment(
            String reportId, String commentId, String content, FixrUser author) {
        UUID reportUUID = parseId(reportId, "reportId");
        UUID commentUUID = parseId(commentId, "commentId");
        ReportComment comment = commentRepo.findByCommentIdAndReport_ReportId(commentUUID, reportUUID)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found"));
        if (!comment.getAuthor().getUserId().equals(author.getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the comment author can edit it");
        }
        String normalizedContent = content == null ? "" : content.strip();
        if (normalizedContent.isEmpty() || normalizedContent.length() > 5000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Comment must contain 1 to 5000 characters");
        }
        comment.setContent(normalizedContent);
        commentRepo.saveAndFlush(comment);
        return toCommentResponse(comment);
    }

    @Transactional
    public void deleteComment(String reportId, String commentId, FixrUser actor) {
        UUID reportUUID = parseId(reportId, "reportId");
        UUID commentUUID = parseId(commentId, "commentId");
        Report report = findReport(reportUUID);
        ReportComment comment = commentRepo.findByCommentIdAndReport_ReportId(commentUUID, reportUUID)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found"));
        boolean author = comment.getAuthor().getUserId().equals(actor.getUserId());
        boolean reportOwner = report.getReporter().getUserId().equals(actor.getUserId());
        if (!author && !reportOwner) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the comment author or report owner can delete it");
        }
        commentRepo.delete(comment);
    }

    @Transactional
    public ReportVoteResponseDto voteOnReport(String reportId, FixrUser user, ReportVoteType voteType) {
        if (voteType == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vote type is required");
        UUID parsedReportId = parseId(reportId, "reportId");
        Report report = repo.findForValidation(parsedReportId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found"));
        UserValidityProfile profile = validityProfileRepo.findById(user.getUserId())
                .orElseGet(() -> validityProfileRepo.save(new UserValidityProfile(user)));
        BigDecimal weight = profile.getValidityScore().divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
        ReportVote vote = voteRepo.findByReportReportIdAndUserUserId(report.getReportId(), user.getUserId())
                .orElse(null);
        ReportVoteType previousVoteType = vote == null ? null : vote.getVoteType();
        if (vote == null) {
            vote = new ReportVote(report, user, voteType, weight);
        } else {
            voteRevisionRepo.save(new ReportVoteRevision(vote, "UPDATED"));
            vote.setVoteType(voteType);
            vote.setWeightAtVote(weight);
        }
        vote.setVoteType(voteType);
        voteRepo.saveAndFlush(vote);
        if (voteType == ReportVoteType.UPVOTE
                && previousVoteType != ReportVoteType.UPVOTE
                && !isReportOwner(user, report)) {
            createReportNotification(report.getReporter(), ReportActivityEvent.UPVOTE,
                    NotificationSourceEntityType.Vote, vote.getId().toString());
        }
        leaderboardProjectionService.enqueue(user.getUserId());
        abuseDetectionService.inspectVote(report, user, vote);
        validationOutboxRepo.save(new ValidationOutboxEvent(report.getReportId()));
        return voteSummary(report.getReportId(), voteType);
    }

    @Transactional
    public void removeVote(String reportId, FixrUser user) {
        UUID reportUUID = parseId(reportId, "reportId");
        repo.findForValidation(reportUUID).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found"));
        voteRepo.findByReportReportIdAndUserUserId(reportUUID, user.getUserId())
                .ifPresent(vote -> {
                    voteRevisionRepo.save(new ReportVoteRevision(vote, "REMOVED"));
                    voteRepo.delete(vote);
                    leaderboardProjectionService.enqueue(user.getUserId());
                });
        validationOutboxRepo.save(new ValidationOutboxEvent(reportUUID));
    }

    public void ensureReportOwner(String reportId, FixrUser user) {
        Report report = findReport(reportId);
        if (!report.getReporter().getUserId().equals(user.getUserId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Report does not belong to user");
        }
    }

    // Report following
    public void followReport(String reportId, FixrUser fixrUser){
        Report report = repo.findById(UUID.fromString(reportId)).orElseThrow(()-> new EntityNotFoundException("Invalid reportId "+reportId));
        Optional<ReportFollow> existingFollow = reportFollowRepo.findByReportAndFollower(report, fixrUser);
        if (existingFollow.isEmpty()) {
            ReportFollow reportFollow = new ReportFollow(fixrUser, report);
            reportFollowRepo.save(reportFollow);
            if (!isReportOwner(fixrUser, report)) {
                createReportNotification(report.getReporter(), ReportActivityEvent.FOLLOW, report.getReportId());
            }
        }
    }

    public void unFollowReport(String reportId, FixrUser fixrUser){
        Report report = repo.findById(UUID.fromString(reportId)).orElseThrow(()-> new EntityNotFoundException("Invalid reportId "+reportId));
        Optional<ReportFollow> existingFollow = reportFollowRepo.findByReportAndFollower(report, fixrUser);
        existingFollow.ifPresent(reportFollow -> {
            reportFollowRepo.delete(reportFollow);
            if (!isReportOwner(fixrUser, report)) {
                createReportNotification(fixrUser, ReportActivityEvent.UNFOLLOW, report.getReportId());
            }
        });
    }

    private boolean isReportOwner(FixrUser actor, Report report) {
        return report.getReporter().getUserId().equals(actor.getUserId());
    }


    private ReportVoteResponseDto voteSummary(UUID reportId, ReportVoteType viewerVote) {
        return new ReportVoteResponseDto(
                viewerVote,
                voteRepo.countByReport_ReportIdAndVoteType(reportId, ReportVoteType.UPVOTE),
                voteRepo.countByReport_ReportIdAndVoteType(reportId, ReportVoteType.DOWNVOTE));
    }

    private Report findReport(String reportId) {
        return findReport(parseId(reportId, "reportId"));
    }

    private UUID parseId(String value, String name) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + name);
        }
    }

    private Report findReport(UUID reportId) {
        return repo.findById(reportId).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, String.format("Report with reportId %s does not exist", reportId)));
    }

    private PageRequest commentPage(int pageNumber, int pageSize) {
        if (pageNumber < 0 || pageSize < 1 || pageSize > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Comment pagination must use page >= 0 and pageSize from 1 to 100");
        }
        return PageRequest.of(pageNumber, pageSize, Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private ReportCommentResponseDto toCommentResponse(ReportComment comment) {
        return new ReportCommentResponseDto(
                comment.getCommentId(), comment.getContent(), comment.getAuthor().getUsername(),
                comment.getCreatedAt(), comment.getUpdatedAt());
    }

}
