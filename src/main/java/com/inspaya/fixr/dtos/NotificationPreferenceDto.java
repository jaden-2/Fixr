package com.inspaya.fixr.dtos;

import com.inspaya.fixr.enums.notification.NotificationPriority;

public record NotificationPreferenceDto(boolean subscribed, NotificationPriority priority) {
}
