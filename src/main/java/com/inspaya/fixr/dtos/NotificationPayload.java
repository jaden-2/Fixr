package com.inspaya.fixr.dtos;

import java.time.ZonedDateTime;

public record NotificationPayload(
        String event,
        String title,
        String description,
        String link
) {

}
