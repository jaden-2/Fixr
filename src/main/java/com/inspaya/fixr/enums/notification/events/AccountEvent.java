package com.inspaya.fixr.enums.notification.events;

import com.inspaya.fixr.enums.notification.NotificationCategory;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import com.inspaya.fixr.enums.notification.NotificationPriority;

import java.util.Set;

public enum AccountEvent implements NotificationEvent{
    ACCOUNT_CREATION(Set.of(NotificationChannel.Email), NotificationPriority.Medium,"account_creation", true),
    ;

    private final Set<NotificationChannel> channels;
    private final NotificationPriority priority;
    private final NotificationCategory category;
    private final String eventKey;
    private final boolean mandatory;
    private final String event;

    AccountEvent(Set<NotificationChannel> channels, NotificationPriority priority, String event, boolean mandatory){
        this.channels = channels;
        this.priority = priority;
        this.category = NotificationCategory.Account;
        this.eventKey = createKey(event);
        this.mandatory = mandatory;
        this.event = event;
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
