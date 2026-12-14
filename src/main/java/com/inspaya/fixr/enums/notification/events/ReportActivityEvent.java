package com.inspaya.fixr.enums.notification.events;

import com.inspaya.fixr.enums.notification.NotificationCategory;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import com.inspaya.fixr.enums.notification.NotificationPriority;

import java.util.Set;

public enum ReportActivityEvent implements NotificationEvent {
    SUBMITTED(Set.of( NotificationChannel.InApp), NotificationPriority.Low, NotificationCategory.Activity, "report_submitted", false ),
    PROCESSING(Set.of( NotificationChannel.InApp), NotificationPriority.Low, NotificationCategory.Activity, "report_processing", false ),
    DUPLICATE(Set.of(NotificationChannel.Email, NotificationChannel.InApp), NotificationPriority.Medium, NotificationCategory.Activity, "duplicate_report", false ),
    Failed(Set.of(NotificationChannel.Email, NotificationChannel.InApp), NotificationPriority.Medium, NotificationCategory.Activity, "report_processing_failed", false ),
    DELETED(Set.of( NotificationChannel.InApp), NotificationPriority.Low, NotificationCategory.Activity, "report_deleted", false ),
    PUBLISHED(Set.of(NotificationChannel.Email, NotificationChannel.InApp), NotificationPriority.Medium, NotificationCategory.Activity, "report_published", false ),
    UPVOTE(Set.of(NotificationChannel.Email, NotificationChannel.InApp), NotificationPriority.Low, NotificationCategory.Activity, "report_upvote", false ),
    FOLLOW(Set.of(NotificationChannel.Email, NotificationChannel.InApp), NotificationPriority.Low, NotificationCategory.Activity, "report_follow", false ),
    COMMENT(Set.of(NotificationChannel.Email, NotificationChannel.InApp), NotificationPriority.Medium, NotificationCategory.Activity, "report_comment", false ),
    UNFOLLOW(Set.of(NotificationChannel.Email, NotificationChannel.InApp), NotificationPriority.Low, NotificationCategory.Activity, "report_unfollow", false ),
    ;

    private final Set<NotificationChannel> channels;
    private final NotificationPriority priority;
    private final NotificationCategory category;
    private final String eventKey;
    private final boolean mandatory;
    private final String event;

    ReportActivityEvent(Set<NotificationChannel> channels, NotificationPriority priority, NotificationCategory category, String event, boolean mandatory) {
        this.channels = channels;
        this.priority = priority;
        this.category = category;
        this.event = event;
        this.eventKey = createKey(event);
        this.mandatory = mandatory;
    }

    @Override
    public Set<NotificationChannel> defaultChannels() {
        return channels;
    }

    @Override
    public NotificationPriority defaultPriority() {
        return priority;
    }

    @Override
    public NotificationCategory category() {
        return category;
    }

    @Override
    public String key() {
        return eventKey;
    }

    @Override
    public String event() {
        return event;
    }

    @Override
    public boolean mandatory() {
        return mandatory;
    }
}
