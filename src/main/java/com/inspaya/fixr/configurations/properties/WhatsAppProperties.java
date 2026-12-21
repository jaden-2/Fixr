package com.inspaya.fixr.configurations.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fixr.whatsapp")
public record WhatsAppProperties(
        String businessPhoneNumberId,
        String apiVersion,
        String accessToken,
        String appSecret,
        String webhookVerifyToken
) {
}
