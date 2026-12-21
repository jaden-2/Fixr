package com.inspaya.fixr.services.whatsapp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inspaya.fixr.configurations.properties.WhatsAppProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

@Service
@Slf4j
@RequiredArgsConstructor
public class WhatsAppWebhookService {
    private static final String SIGNATURE_PREFIX = "sha256=";
    private static final String WEBHOOK_OBJECT = "whatsapp_business_account";

    private final WhatsAppProperties properties;
    private final ObjectMapper mapper;

    public boolean isValidVerificationToken(String suppliedToken) {
        String configuredToken = properties.webhookVerifyToken();
        return StringUtils.hasText(configuredToken)
                && StringUtils.hasText(suppliedToken)
                && MessageDigest.isEqual(
                        configuredToken.getBytes(StandardCharsets.UTF_8),
                        suppliedToken.getBytes(StandardCharsets.UTF_8));
    }

    public boolean isValidSignature(byte[] payload, String signatureHeader) {
        String appSecret = properties.appSecret();
        if (!StringUtils.hasText(appSecret) || payload == null || !StringUtils.hasText(signatureHeader)
                || !signatureHeader.startsWith(SIGNATURE_PREFIX)) {
            return false;
        }

        try {
            byte[] suppliedSignature = HexFormat.of().parseHex(signatureHeader.substring(SIGNATURE_PREFIX.length()));
            if (suppliedSignature.length != 32) return false;

            Mac hmac = Mac.getInstance("HmacSHA256");
            hmac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expectedSignature = hmac.doFinal(payload);
            return MessageDigest.isEqual(expectedSignature, suppliedSignature);
        } catch (IllegalArgumentException exception) {
            return false;
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to verify WhatsApp webhook signature", exception);
        }
    }

    public void acceptCallback(byte[] payload) {
        final JsonNode root;
        try {
            root = mapper.readTree(payload);
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid WhatsApp webhook JSON");
        }

        if (root == null || !WEBHOOK_OBJECT.equals(root.path("object").asText())
                || !root.path("entry").isArray()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid WhatsApp webhook payload");
        }

        int entryCount = root.path("entry").size();
        int changeCount = 0;
        int messageCount = 0;
        int statusCount = 0;
        for (JsonNode entry : root.path("entry")) {
            JsonNode changes = entry.path("changes");
            if (!changes.isArray()) continue;
            changeCount += changes.size();
            for (JsonNode change : changes) {
                JsonNode value = change.path("value");
                if (value.path("messages").isArray()) messageCount += value.path("messages").size();
                if (value.path("statuses").isArray()) statusCount += value.path("statuses").size();
            }
        }

        log.info("Accepted WhatsApp webhook with {} entries, {} changes, {} messages and {} statuses",
                entryCount, changeCount, messageCount, statusCount);
    }
}
