package com.inspaya.fixr.configurations.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fixr.client")
public record FrontendProperties(
        String baseUrl,
        String createReportPath,
        String passwordResetPath,
        String viewExistingReportPath,
        String privacyPath,
        String termsPath
) {
}
