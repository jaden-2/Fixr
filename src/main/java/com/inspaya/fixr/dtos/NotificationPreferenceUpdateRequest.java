package com.inspaya.fixr.dtos;

import com.inspaya.fixr.enums.notification.NotificationPriority;
import jakarta.validation.constraints.NotNull;

public record NotificationPreferenceUpdateRequest(
        @NotNull Boolean subscribed,
        @NotNull NotificationPriority priority
) {
}
