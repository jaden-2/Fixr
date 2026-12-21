package com.inspaya.fixr.services.whatsapp;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.inspaya.fixr.configurations.properties.WhatsAppProperties;
import com.inspaya.fixr.dtos.WhatsAppTemplateMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class WhatsAppService {
    private final WhatsAppProperties properties;

    private record Language(String code) {}
    private record Parameter(String type, String text) {}
    private record Component(String type, List<Parameter> parameters) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record Template(String name, Language language, List<Component> components) {}

    private record Payload(
            @JsonProperty("messaging_product") String messagingProduct,
            String to,
            String type,
            Template template
    ) {}

    public void sendTemplateMessage(String recipient, WhatsAppTemplateMessage message) {
        if (!StringUtils.hasText(recipient)) {
            throw new IllegalArgumentException("WhatsApp recipient phone number is required");
        }
        if (message == null || !StringUtils.hasText(message.templateName())
                || !StringUtils.hasText(message.languageCode())) {
            throw new IllegalArgumentException("WhatsApp template name and language are required");
        }
        validateConfiguration();

        List<String> bodyParameters = message.bodyParameters() == null ? List.of() : message.bodyParameters();
        List<Component> components = bodyParameters.isEmpty() ? null : List.of(new Component(
                "body",
                bodyParameters.stream().map(value -> new Parameter("text", value)).toList()
        ));
        Payload payload = new Payload(
                "whatsapp",
                recipient,
                "template",
                new Template(message.templateName(), new Language(message.languageCode()), components)
        );

        try {
            client().post()
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            log.error("WhatsApp template send failed with {}", exception.getMessage());
            throw exception;
        }
    }

    private RestClient client() {
        return RestClient.builder()
                .baseUrl(String.format(
                        "https://graph.facebook.com/%s/%s/messages",
                        properties.apiVersion(), properties.businessPhoneNumberId()))
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.accessToken())
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    private void validateConfiguration() {
        if (!StringUtils.hasText(properties.apiVersion())
                || !StringUtils.hasText(properties.businessPhoneNumberId())
                || !StringUtils.hasText(properties.accessToken())) {
            throw new IllegalStateException("WhatsApp Cloud API configuration is incomplete");
        }
    }
}
