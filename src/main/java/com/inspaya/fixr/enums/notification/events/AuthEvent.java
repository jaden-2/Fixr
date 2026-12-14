package com.inspaya.fixr.enums.notification.events;

import com.inspaya.fixr.enums.notification.NotificationCategory;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import com.inspaya.fixr.enums.notification.NotificationPriority;

import java.util.Set;

public enum AuthEvent implements NotificationEvent{
    ACCOUNT_VERIFICATION(Set.of(NotificationChannel.Email), NotificationPriority.High, "email_verification", true ),
    PASSWORD_RESET(Set.of(NotificationChannel.Email), NotificationPriority.High, "password_reset", true ),
    LOG_IN(Set.of(NotificationChannel.Email, NotificationChannel.InApp), NotificationPriority.High,"login", true );

    private final Set<NotificationChannel> channels;
    private final NotificationPriority priority;
    private final NotificationCategory category;
    private final String eventKey;
    private final boolean mandatory;
    private final String event;

    AuthEvent(Set<NotificationChannel> channels, NotificationPriority priority, String event, boolean mandatory) {
        this.channels = channels;
        this.priority = priority;
        this.category = NotificationCategory.Security;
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
