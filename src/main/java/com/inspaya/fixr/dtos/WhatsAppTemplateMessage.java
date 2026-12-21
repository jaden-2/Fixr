package com.inspaya.fixr.dtos;

import java.util.List;

public record WhatsAppTemplateMessage(
        String templateName,
        String languageCode,
        List<String> bodyParameters
) {
}
