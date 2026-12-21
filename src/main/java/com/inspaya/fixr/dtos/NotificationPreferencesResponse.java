package com.inspaya.fixr.dtos;

public record NotificationPreferencesResponse(
        NotificationPreferenceDto inApp,
        NotificationPreferenceDto email,
        NotificationPreferenceDto whatsapp
) {
}
