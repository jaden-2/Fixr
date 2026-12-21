package com.inspaya.fixr.services.email;

import com.resend.Resend;
import com.resend.core.exception.ResendException;
import com.resend.services.emails.model.CreateEmailOptions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

@Service
@Slf4j
@RequiredArgsConstructor
public class EmailServiceProvider implements EmailService{
    private final EmailTemplateEngine engine;
    private final Resend provider;
    private final BlockingQueue<EmailJob> queue = new LinkedBlockingQueue<>();

    private record EmailJob(String html, String subject, String recipient) {}

    @Override
    public void sendNotificationEmail(String recipient, EmailTemplateEngine.RenderedEmail email) {
        enqueue(email.html(), email.subject(), recipient);
    }

    private void enqueue(String html, String subject, String recipient) {
        if (recipient == null || recipient.isBlank()) {
            log.warn("Skipping email with subject '{}' because recipient is blank", subject);
            return;
        }
        queue.add(new EmailJob(html, subject, recipient));
    }

    /** Dispatches one message every 200 ms, capping the process at Resend's 5 messages per second. */
    @Scheduled(fixedDelayString = "${fixr.email.dispatch-interval-ms:200}")
    public void dispatchNextEmail() {
        EmailJob job = queue.poll();
        if (job != null) sendEmail(job.html(), job.subject(), job.recipient());
    }

    private void sendEmail(String html, String title, String recipient){
        CreateEmailOptions emailOptions = CreateEmailOptions.builder()
                        .html(html)
                        .to(recipient)
                        .from("Fixr notification <no-reply@notification.fixr.ng>")
                        .subject(title)
                        .build();

        try {
            provider.emails().send(emailOptions);

        } catch (ResendException e) {
            log.error("Failed to send email notification to {} because {}", recipient, e.getLocalizedMessage());
        }
    }

}
