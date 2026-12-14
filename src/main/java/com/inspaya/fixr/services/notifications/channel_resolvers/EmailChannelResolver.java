package com.inspaya.fixr.services.notifications.channel_resolvers;

import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import com.inspaya.fixr.enums.notification.events.AuthEvent;
import com.inspaya.fixr.enums.notification.events.ReportActivityEvent;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.function.Function;

@Service
public class EmailChannelResolver implements ChannelResolver<String> {
    private final Map<String, Function<Notification, String>> eventResolvers = Map.ofEntries(
            Map.entry(AuthEvent.ACCOUNT_VERIFICATION.key(), this::resolveAccountVerification),
            Map.entry(AuthEvent.PASSWORD_RESET.key(), this::resolvePasswordReset),
            Map.entry(AuthEvent.LOG_IN.key(), this::resolveLogin),
            Map.entry(ReportActivityEvent.DUPLICATE.key(), this::resolveDuplicateReport),
            Map.entry(ReportActivityEvent.Failed.key(), this::resolveReportProcessingFailed),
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
    public Map<String, Function<Notification, String>> eventResolvers() {
        return eventResolvers;
    }

    private String resolveAccountVerification(Notification notification) { return resolve(notification, "security/email_verification"); }
    private String resolvePasswordReset(Notification notification) { return resolve(notification, "security/password_reset"); }
    private String resolveLogin(Notification notification) { return resolve(notification, "security/login"); }
    private String resolveDuplicateReport(Notification notification) { return resolve(notification, "activity/duplicate_report"); }
    private String resolveReportProcessingFailed(Notification notification) { return resolve(notification, "activity/report_processing_failed"); }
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
