package com.inspaya.fixr.services.notifications.channel_resolvers;

import com.inspaya.fixr.configurations.properties.FrontendProperties;
import com.inspaya.fixr.dtos.NotificationPayload;
import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.entities.report.Report;
import com.inspaya.fixr.entities.report.ReportComment;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import com.inspaya.fixr.enums.notification.NotificationSourceEntityType;
import com.inspaya.fixr.enums.notification.events.AuthEvent;
import com.inspaya.fixr.enums.notification.events.ReportActivityEvent;
import com.inspaya.fixr.repositories.ReportCommentRepo;
import com.inspaya.fixr.repositories.ReportRepo;
import com.inspaya.fixr.repositories.ReportVoteRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class InAppChannelResolver implements ChannelResolver<String> {
    private final JsonMapper mapper;
    private final FrontendProperties frontend;
    private final ReportRepo reportRepo;
    private final ReportCommentRepo reportCommentRepo;
    private final ReportVoteRepo reportVoteRepo;

    private final Map<String, Function<Notification, String>> eventResolvers = Map.ofEntries(
            Map.entry(AuthEvent.LOG_IN.key(), this::resolveLogin),
            Map.entry(ReportActivityEvent.SUBMITTED.key(), this::resolveReportSubmitted),
            Map.entry(ReportActivityEvent.PROCESSING.key(), this::resolveReportProcessing),
            Map.entry(ReportActivityEvent.DUPLICATE.key(), this::resolveDuplicateReport),
            Map.entry(ReportActivityEvent.Failed.key(), this::resolveReportProcessingFailed),
            Map.entry(ReportActivityEvent.DELETED.key(), this::resolveReportDeleted),
            Map.entry(ReportActivityEvent.PUBLISHED.key(), this::resolveReportPublished),
            Map.entry(ReportActivityEvent.UPVOTE.key(), this::resolveReportUpvote),
            Map.entry(ReportActivityEvent.FOLLOW.key(), this::resolveReportFollow),
            Map.entry(ReportActivityEvent.COMMENT.key(), this::resolveReportComment),
            Map.entry(ReportActivityEvent.UNFOLLOW.key(), this::resolveReportUnfollow)
    );

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.InApp;
    }

    @Override
    public Map<String, Function<Notification, String>> eventResolvers() {
        return eventResolvers;
    }

    private String resolveLogin(Notification notification) {
        return payload(notification, "New login", "A new login was detected on your Fixr account.", frontend.baseUrl());
    }

    private String resolveReportSubmitted(Notification notification) {
        return reportPayload(notification, "Report submitted", "Your report has been submitted.");
    }

    private String resolveReportProcessing(Notification notification) {
        return reportPayload(notification, "Report processing", "We have started processing your report.");
    }

    private String resolveDuplicateReport(Notification notification) {
        Report report = report(notification);
        return payload(notification, "Similar report found", "Your report ‘" + report.getTitle()
                + "’ matches an existing report. We’ll connect it with the existing discussion.", reportLink(report));
    }

    private String resolveReportProcessingFailed(Notification notification) {
        return reportPayload(notification, "Report processing failed", "We could not process your report. Please try again.");
    }

    private String resolveReportDeleted(Notification notification) {
        Report report = deletedReport(notification);
        return payload(notification, "Report deleted",
                "Your report is no longer available (‘" + report.getTitle() + "’).", reportLink(report));
    }

    private String resolveReportPublished(Notification notification) {
        return reportPayload(notification, "Report published", "Your report is now live on Fixr.");
    }

    private String resolveReportUpvote(Notification notification) {
        Report report = reportFromVote(notification);
        return payload(notification, "Your report received support", "Someone upvoted ‘" + report.getTitle() + "’.", reportLink(report));
    }

    private String resolveReportFollow(Notification notification) {
        Report report = report(notification);
        return payload(notification, "Someone followed your report", "Someone is now following ‘" + report.getTitle() + "’.", reportLink(report));
    }

    private String resolveReportComment(Notification notification) {
        ReportComment comment = reportCommentRepo.findById(UUID.fromString(notification.getSourceEntityId()))
                .orElseThrow(() -> new IllegalStateException("Comment notification source was not found"));
        return payload(notification, "New comment on your report", comment.getAuthor().getUsername()
                + " commented on ‘" + comment.getReport().getTitle() + "’.", reportLink(comment.getReport()));
    }

    private String resolveReportUnfollow(Notification notification) {
        return reportPayload(notification, "Report unfollowed", "You have unfollowed this report.");
    }

    private String reportPayload(Notification notification, String title, String description) {
        Report report = report(notification);
        return payload(notification, title, description + " (‘" + report.getTitle() + "’).", reportLink(report));
    }

    private Report report(Notification notification) {
        if (notification.getSourceEntityType() != NotificationSourceEntityType.Report) {
            throw new IllegalStateException("Expected Report source for " + notification.getNotificationEventKey());
        }
        return reportRepo.findById(UUID.fromString(notification.getSourceEntityId()))
                .orElseThrow(() -> new IllegalStateException("Report notification source was not found"));
    }

    private Report deletedReport(Notification notification) {
        if (notification.getSourceEntityType() != NotificationSourceEntityType.Report) {
            throw new IllegalStateException("Expected Report source for " + notification.getNotificationEventKey());
        }
        return reportRepo.findByIdIncludingDeleted(UUID.fromString(notification.getSourceEntityId()))
                .orElseThrow(() -> new IllegalStateException("Deleted report notification source was not found"));
    }

    private Report reportFromVote(Notification notification) {
        if (notification.getSourceEntityType() != NotificationSourceEntityType.Vote) {
            throw new IllegalStateException("Expected Vote source for " + notification.getNotificationEventKey());
        }
        return reportVoteRepo.findById(UUID.fromString(notification.getSourceEntityId())).map(vote -> vote.getReport())
                .orElseThrow(() -> new IllegalStateException("Vote notification source was not found"));
    }

    private String reportLink(Report report) {
        String route = frontend.viewExistingReportPath();
        if (route == null || route.isBlank()) throw new IllegalStateException("fixr.client.view-existing-report-path is required");
        String reportId = report.getReportId().toString();
        if (route.contains("{reportId}")) route = route.replace("{reportId}", reportId);
        else route = route.replaceAll("/+$", "") + "/" + reportId;
        if (route.startsWith("https://") || route.startsWith("http://")) return route;
        if (frontend.baseUrl() == null || frontend.baseUrl().isBlank()) throw new IllegalStateException("fixr.client.base-url is required");
        return frontend.baseUrl().replaceAll("/+$", "") + "/" + route.replaceAll("^/+", "");
    }

    private String payload(Notification notification, String title, String description, String link) {
        try {
            return mapper.writeValueAsString(new NotificationPayload(
                    notification.getNotificationEventKey(), title, description, link));
        } catch (Exception e) {
            throw new IllegalStateException("Could not serialize in-app notification " + notification.getNotificationId(), e);
        }
    }
}
