package com.inspaya.fixr.dtos;

import com.inspaya.fixr.enums.notification.NotificationStatus;

import java.time.ZonedDateTime;

public record InAppNotificationHistoryItem(
        String notificationId,
        NotificationStatus status,
        NotificationPayload payload,
        ZonedDateTime createdAt,
        ZonedDateTime sentAt
) {
}
