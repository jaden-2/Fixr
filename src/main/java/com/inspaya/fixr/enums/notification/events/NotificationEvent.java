package com.inspaya.fixr.enums.notification.events;

import com.inspaya.fixr.enums.notification.NotificationCategory;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import com.inspaya.fixr.enums.notification.NotificationPriority;

import java.util.Set;

public interface NotificationEvent {
    Set<NotificationChannel> defaultChannels();
    NotificationPriority defaultPriority();
    NotificationCategory category();
    String key();
    String event();
    boolean mandatory();

    default String createKey(String event){
        return String.format("%s.%s", category().name(), event);
    }
}

/*
* Fixr notification events include */
