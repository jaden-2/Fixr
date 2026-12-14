package com.inspaya.fixr.services.notifications;

import com.inspaya.fixr.enums.notification.NotificationSourceEntityType;

public record NotificationSource(
        NotificationSourceEntityType type,
        String notificationSourceEntityId
) {
}
