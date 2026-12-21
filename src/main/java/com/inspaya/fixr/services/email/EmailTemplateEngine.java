package com.inspaya.fixr.services.email;

import com.inspaya.fixr.configurations.properties.FrontendProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class EmailTemplateEngine {
    private final TemplateEngine engine;
    private final FrontendProperties frontend;

    public record RenderedEmail(String subject, String html) {}

    public RenderedEmail accountCreation(String name) {
        name = required(name, "name");
        Context context = baseContext();
        context.setVariable("name", name);
        context.setVariable("create_report_link", link(frontend.createReportPath()));
        return render("emails/account-creation", "Welcome to Fixr, " + name + "!", context);
    }

    public RenderedEmail login(String name, String loginDate, String loginTime, String device, String location) {
        Context context = baseContext();
        context.setVariable("name", required(name, "name"));
        context.setVariable("login_date", required(loginDate, "login_date"));
        context.setVariable("login_time", required(loginTime, "login_time"));
        context.setVariable("device", device);
        context.setVariable("location", location);
        context.setVariable("password_reset_link", link(frontend.passwordResetPath()));
        return render("emails/login", "New login to your Fixr account", context);
    }

    public RenderedEmail accountVerification(String name, String otpCode, String expiryDuration) {
        Context context = baseContext();
        context.setVariable("name", required(name, "name"));
        context.setVariable("otp_code", required(otpCode, "otp_code"));
        context.setVariable("expiry_duration", required(expiryDuration, "expiry_duration"));
        return render("emails/account-verification", "Verify your Fixr account", context);
    }

    public RenderedEmail passwordReset(String name, String otpCode, String expiryDuration) {
        Context context = baseContext();
        context.setVariable("name", required(name, "name"));
        context.setVariable("otp_code", required(otpCode, "otp_code"));
        context.setVariable("expiry_duration", required(expiryDuration, "expiry_duration"));
        return render("emails/password-reset", "Reset your Fixr password", context);
    }

    public RenderedEmail duplicateReport(
            String name, String reportTitle, String reportLocation, String existingReportLink) {
        Context context = baseContext();
        context.setVariable("name", required(name, "name"));
        context.setVariable("report_title", required(reportTitle, "report_title"));
        context.setVariable("report_location", required(reportLocation, "report_location"));
        context.setVariable("existing_report_link", required(existingReportLink, "existing_report_link"));
        return render("emails/report-duplicate", "Your report matches an existing report", context);
    }

    public RenderedEmail reportFailed(String name, String reportTitle, String supportEmail) {
        Context context = baseContext();
        context.setVariable("name", required(name, "name"));
        context.setVariable("report_title", required(reportTitle, "report_title"));
        context.setVariable("support_email", supportEmail);
        context.setVariable("create_report_link", link(frontend.createReportPath()));
        return render("emails/report-failed", "We couldn’t process your report", context);
    }

    public RenderedEmail reportPublished(String name, String reportTitle, String reportLocation, String reportLink) {
        Context context = baseContext();
        context.setVariable("name", required(name, "name"));
        context.setVariable("report_title", required(reportTitle, "report_title"));
        context.setVariable("report_location", required(reportLocation, "report_location"));
        context.setVariable("report_link", required(reportLink, "report_link"));
        return render("emails/report-published", "Your report is now live on Fixr!", context);
    }

    public RenderedEmail reportUpvote(String name, String reportTitle, String reportLink) {
        Context context = baseContext();
        context.setVariable("name", required(name, "name"));
        context.setVariable("report_title", required(reportTitle, "report_title"));
        context.setVariable("report_link", required(reportLink, "report_link"));
        return render("emails/report-upvote", "Someone supports your report on Fixr", context);
    }

    public RenderedEmail reportFollow(String name, String reportTitle, String reportLocation, String reportLink) {
        Context context = baseContext();
        context.setVariable("name", required(name, "name"));
        context.setVariable("report_title", required(reportTitle, "report_title"));
        context.setVariable("report_location", required(reportLocation, "report_location"));
        context.setVariable("report_link", required(reportLink, "report_link"));
        return render("emails/report-follow", "Someone is following your report", context);
    }

    public RenderedEmail reportComment(
            String name, String reportTitle, String commenterName, String commentText, String reportLink) {
        Context context = baseContext();
        context.setVariable("name", required(name, "name"));
        context.setVariable("report_title", required(reportTitle, "report_title"));
        context.setVariable("commenter_name", required(commenterName, "commenter_name"));
        context.setVariable("comment_text", required(commentText, "comment_text"));
        context.setVariable("report_link", required(reportLink, "report_link"));
        return render("emails/report-comment", "Someone commented on your report", context);
    }

    public RenderedEmail reportUnfollow(String name, String reportTitle, String reportLink) {
        Context context = baseContext();
        context.setVariable("name", required(name, "name"));
        context.setVariable("report_title", required(reportTitle, "report_title"));
        context.setVariable("report_link", required(reportLink, "report_link"));
        return render("emails/report-unfollow", "You’ve unfollowed a report", context);
    }

    public String otpEmailTemplate(String otp, Duration duration) {
        Context context = baseContext();
        context.setVariable("otp", otp);
        context.setVariable("expiryMinutes", duration.toMinutes());
        return engine.process("emails/otp", context);
    }

    public String reportLink(String reportId) {
        String route = required(frontend.viewExistingReportPath(), "fixr.client.view-existing-report-path");
        String id = required(reportId, "report_id");
        if (route.contains("{reportId}")) {
            route = route.replace("{reportId}", id);
        } else {
            route = route.replaceAll("/+$", "") + "/" + id;
        }
        return link(route);
    }

    private Context baseContext() {
        Context context = new Context();
        context.setVariable("app_url", required(frontend.baseUrl(), "fixr.client.base-url"));
        context.setVariable("privacy_link", link(frontend.privacyPath()));
        context.setVariable("terms_link", link(frontend.termsPath()));
        return context;
    }

    private String link(String path) {
        String configuredPath = required(path, "frontend link path");
        if (configuredPath.startsWith("https://") || configuredPath.startsWith("http://")) return configuredPath;
        return frontend.baseUrl().replaceAll("/+$", "") + "/" + configuredPath.replaceAll("^/+", "");
    }

    private RenderedEmail render(String template, String subject, Context context) {
        return new RenderedEmail(subject, engine.process(template, context));
    }

    private String required(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException("Email is missing required field " + field);
        }
        return value.strip();
    }
}
