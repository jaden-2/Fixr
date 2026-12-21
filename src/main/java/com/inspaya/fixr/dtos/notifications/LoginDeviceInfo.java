package com.inspaya.fixr.dtos.notifications;

import java.time.ZonedDateTime;

public record LoginDeviceInfo(String device, String location, ZonedDateTime occurredAt) {
}
