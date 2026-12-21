package com.inspaya.fixr.services.notifications.channel_resolvers;

import com.inspaya.fixr.entities.FixrUser;
import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.entities.report.DuplicateReportResult;
import com.inspaya.fixr.entities.report.Report;
import com.inspaya.fixr.entities.report.ReportComment;
import com.inspaya.fixr.dtos.notifications.LoginDeviceInfo;
import com.inspaya.fixr.dtos.notifications.OtpNotificationPayload;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import com.inspaya.fixr.enums.notification.NotificationSourceEntityType;
import com.inspaya.fixr.enums.notification.events.AccountEvent;
import com.inspaya.fixr.enums.notification.events.AuthEvent;
import com.inspaya.fixr.enums.notification.events.ReportActivityEvent;
import com.inspaya.fixr.repositories.DuplicateReportResultRepo;
import com.inspaya.fixr.repositories.ReportCommentRepo;
import com.inspaya.fixr.repositories.ReportRepo;
import com.inspaya.fixr.repositories.ReportVoteRepo;
import com.inspaya.fixr.services.email.EmailTemplateEngine;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class EmailChannelResolver implements ChannelResolver<EmailTemplateEngine.RenderedEmail> {
    private static final DateTimeFormatter LOGIN_DATE = DateTimeFormatter.ofPattern("MMMM d, yyyy");
    private static final DateTimeFormatter LOGIN_TIME = DateTimeFormatter.ofPattern("h:mm a");

    private final EmailTemplateEngine templates;
    private final JsonMapper mapper;
    private final ReportRepo reportRepo;
    private final ReportCommentRepo reportCommentRepo;
    private final ReportVoteRepo reportVoteRepo;
    private final DuplicateReportResultRepo duplicateReportResultRepo;

    private final Map<String, Function<Notification, EmailTemplateEngine.RenderedEmail>> eventResolvers = Map.ofEntries(
            Map.entry(AccountEvent.ACCOUNT_CREATION.key(), this::resolveAccountCreation),
            Map.entry(AuthEvent.ACCOUNT_VERIFICATION.key(), this::resolveAccountVerification),
            Map.entry(AuthEvent.PASSWORD_RESET.key(), this::resolvePasswordReset),
            Map.entry(AuthEvent.LOG_IN.key(), this::resolveLogin),
            Map.entry(ReportActivityEvent.DUPLICATE.key(), this::resolveDuplicateReport),
            Map.entry(ReportActivityEvent.Failed.key(), this::resolveReportFailed),
            Map.entry(ReportActivityEvent.PUBLISHED.key(), this::resolveReportPublished),
            Map.entry(ReportActivityEvent.UPVOTE.key(), this::resolveReportUpvote),
            Map.entry(ReportActivityEvent.FOLLOW.key(), this::resolveReportFollow),
            Map.entry(ReportActivityEvent.COMMENT.key(), this::resolveReportComment),
            Map.entry(ReportActivityEvent.UNFOLLOW.key(), this::resolveReportUnfollow)
    );

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.Email;
    }

    @Override
    public Map<String, Function<Notification, EmailTemplateEngine.RenderedEmail>> eventResolvers() {
        return eventResolvers;
    }

    private EmailTemplateEngine.RenderedEmail resolveAccountCreation(Notification notification) {
        return templates.accountCreation(name(notification.getRecipient()));
    }

    private EmailTemplateEngine.RenderedEmail resolveAccountVerification(Notification notification) {
        OtpNotificationPayload payload = payload(notification, OtpNotificationPayload.class);
        return templates.accountVerification(name(notification.getRecipient()), payload.otpCode(), payload.expiryDuration());
    }

    private EmailTemplateEngine.RenderedEmail resolvePasswordReset(Notification notification) {
        OtpNotificationPayload payload = payload(notification, OtpNotificationPayload.class);
        return templates.passwordReset(name(notification.getRecipient()), payload.otpCode(), payload.expiryDuration());
    }

    private EmailTemplateEngine.RenderedEmail resolveLogin(Notification notification) {
        LoginDeviceInfo payload = payload(notification, LoginDeviceInfo.class);
        var occurredAt = payload.occurredAt() == null ? notification.getCreatedAt() : payload.occurredAt();
        if (occurredAt == null) throw new IllegalStateException("Login notification has no occurrence time");
        return templates.login(name(notification.getRecipient()), LOGIN_DATE.format(occurredAt),
                LOGIN_TIME.format(occurredAt), payload.device(), payload.location());
    }

    private EmailTemplateEngine.RenderedEmail resolveDuplicateReport(Notification notification) {
        Report report = report(notification);
        var matches = duplicateReportResultRepo.findAllByReport_ReportIdOrderByRankAsc(
                report.getReportId(), PageRequest.of(0, 1));
        String existingLink = matches.stream().findFirst()
                .map(DuplicateReportResult::getDuplicateReport)
                .map(duplicate -> templates.reportLink(duplicate.getReportId().toString()))
                .orElseThrow(() -> new IllegalStateException("Duplicate report notification has no matched report"));
        return templates.duplicateReport(name(notification.getRecipient()), report.getTitle(), location(report), existingLink);
    }

    private EmailTemplateEngine.RenderedEmail resolveReportFailed(Notification notification) {
        Report report = report(notification);
        return templates.reportFailed(name(notification.getRecipient()), report.getTitle(), null);
    }

    private EmailTemplateEngine.RenderedEmail resolveReportPublished(Notification notification) {
        Report report = report(notification);
        return templates.reportPublished(name(notification.getRecipient()), report.getTitle(), location(report), reportLink(report));
    }

    private EmailTemplateEngine.RenderedEmail resolveReportUpvote(Notification notification) {
        Report report = reportFromSource(notification, NotificationSourceEntityType.Vote);
        return templates.reportUpvote(name(notification.getRecipient()), report.getTitle(), reportLink(report));
    }

    private EmailTemplateEngine.RenderedEmail resolveReportFollow(Notification notification) {
        Report report = report(notification);
        return templates.reportFollow(name(notification.getRecipient()), report.getTitle(), location(report), reportLink(report));
    }

    private EmailTemplateEngine.RenderedEmail resolveReportComment(Notification notification) {
        ReportComment comment = reportCommentRepo.findById(UUID.fromString(notification.getSourceEntityId()))
                .orElseThrow(() -> new IllegalStateException("Comment notification source was not found"));
        return templates.reportComment(name(notification.getRecipient()), comment.getReport().getTitle(),
                name(comment.getAuthor()), comment.getContent(), reportLink(comment.getReport()));
    }

    private EmailTemplateEngine.RenderedEmail resolveReportUnfollow(Notification notification) {
        Report report = report(notification);
        return templates.reportUnfollow(name(notification.getRecipient()), report.getTitle(), reportLink(report));
    }

    private Report report(Notification notification) {
        return reportFromSource(notification, NotificationSourceEntityType.Report);
    }

    private Report reportFromSource(Notification notification, NotificationSourceEntityType expectedType) {
        if (notification.getSourceEntityType() != expectedType) {
            throw new IllegalStateException("Expected " + expectedType + " notification source for " + notification.getNotificationEventKey());
        }
        UUID sourceId = UUID.fromString(notification.getSourceEntityId());
        if (expectedType == NotificationSourceEntityType.Report) {
            return reportRepo.findById(sourceId).orElseThrow(() -> new IllegalStateException("Report notification source was not found"));
        }
        return reportVoteRepo.findById(sourceId).map(vote -> vote.getReport())
                .orElseThrow(() -> new IllegalStateException("Vote notification source was not found"));
    }

    private String reportLink(Report report) {
        return templates.reportLink(report.getReportId().toString());
    }

    private String location(Report report) {
        if (report.getCity() != null && StringUtils.hasText(report.getCity().getName())) return report.getCity().getName();
        if (report.getLga() != null && StringUtils.hasText(report.getLga().getName())) return report.getLga().getName();
        if (report.getState() != null && StringUtils.hasText(report.getState().getName())) return report.getState().getName();
        throw new IllegalStateException("Report " + report.getReportId() + " has no location for its email");
    }

    private String name(FixrUser user) {
        String fullName = String.join(" ", user.getFirstname() == null ? "" : user.getFirstname().strip(),
                user.getLastname() == null ? "" : user.getLastname().strip()).strip();
        return StringUtils.hasText(fullName) ? fullName : user.getUsername();
    }

    private <T> T payload(Notification notification, Class<T> type) {
        Object value = notification.getPayload();
        if (value == null) {
            throw new IllegalStateException("Notification " + notification.getNotificationId() + " has no payload for " + type.getSimpleName());
        }
        if (type.isInstance(value)) return type.cast(value);
        return mapper.convertValue(value, type);
    }

}
