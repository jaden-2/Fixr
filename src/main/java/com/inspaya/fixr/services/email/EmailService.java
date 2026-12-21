package com.inspaya.fixr.services.email;

public interface EmailService {
    void sendNotificationEmail(String recipient, EmailTemplateEngine.RenderedEmail email);

}
