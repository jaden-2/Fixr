package com.inspaya.fixr.dtos.notifications;

public record OtpNotificationPayload(String otpCode, String expiryDuration) {
}
