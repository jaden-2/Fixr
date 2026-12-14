package com.inspaya.fixr.services.notifications.channel_resolvers;

import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import com.inspaya.fixr.enums.notification.events.AuthEvent;
import com.inspaya.fixr.enums.notification.events.ReportActivityEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class InAppChannelResolver implements ChannelResolver<String> {
    private final JsonMapper mapper;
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
        return resolve(notification, "login");
    }
    private String resolveReportSubmitted(Notification notification) { return resolve(notification, "activity/report_submitted"); }
    private String resolveReportProcessing(Notification notification) { return resolve(notification, "activity/report_processing"); }
    private String resolveDuplicateReport(Notification notification) { return resolve(notification, "activity/duplicate_report"); }
    private String resolveReportProcessingFailed(Notification notification) { return resolve(notification, "activity/report_processing_failed"); }
    private String resolveReportDeleted(Notification notification) { return resolve(notification, "activity/report_deleted"); }
    private String resolveReportPublished(Notification notification) { return resolve(notification, "activity/report_published"); }
    private String resolveReportUpvote(Notification notification) { return resolve(notification, "activity/report_upvote"); }
    private String resolveReportFollow(Notification notification) { return resolve(notification, "activity/report_follow"); }
    private String resolveReportComment(Notification notification) { return resolve(notification, "activity/report_comment"); }
    private String resolveReportUnfollow(Notification notification) { return resolve(notification, "activity/report_unfollow"); }

    private String resolve(Notification notification, String template) {
        // Event-specific data preparation and rendering belongs in these handlers.
        return template;
    }
}
