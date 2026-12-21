package com.inspaya.fixr.services.notifications;

import com.inspaya.fixr.entities.FixrUserNotificationPreference;
import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.dtos.WhatsAppTemplateMessage;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import com.inspaya.fixr.enums.notification.events.NotificationEvent;
import com.inspaya.fixr.enums.notification.events.NotificationEvents;
import com.inspaya.fixr.services.email.EmailService;
import com.inspaya.fixr.services.email.EmailTemplateEngine;
import com.inspaya.fixr.services.notifications.channel_resolvers.EmailChannelResolver;
import com.inspaya.fixr.services.notifications.channel_resolvers.InAppChannelResolver;
import com.inspaya.fixr.services.notifications.channel_resolvers.WhatsAppChannelResolver;
import com.inspaya.fixr.services.whatsapp.WhatsAppService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@Slf4j
@RequiredArgsConstructor
public class NotificationResolverService {

    private final InAppNotificationService inAppNotificationService;
    private final InAppChannelResolver inAppChannelResolver;
    private final EmailChannelResolver emailChannelResolver;
    private final EmailService emailService;
    private final WhatsAppChannelResolver whatsAppChannelResolver;
    private final WhatsAppService whatsAppService;

    public void resolve(Notification notification){
        NotificationEvent event = getEvent(notification.getNotificationEventKey());

        var channels = event.defaultChannels();
        FixrUserNotificationPreference preference;

        if (channels.contains(NotificationChannel.InApp)){
            preference = notification.getRecipient().getInAppPreference();
            if(shouldSend(event, preference)) {
                // Resolve in-app notification payload
                String notificationPayload = inAppChannelResolver.resolve(notification);
                inAppNotificationService.publish(notification, notificationPayload);
            }
        }

        if(channels.contains(NotificationChannel.Email)){
            preference = notification.getRecipient().getEmailPreference();
            if (preference == null) {
                log.warn("Skipping email notification {} because recipient has no email preference",
                        notification.getNotificationId());
            } else if (shouldSend(event, preference)) {
                String emailAddress = notification.getRecipient().getEmail();
                if (!StringUtils.hasText(emailAddress)) {
                    log.warn("Skipping email notification {} because recipient has no email address",
                            notification.getNotificationId());
                } else {
                    EmailTemplateEngine.RenderedEmail email = emailChannelResolver.resolve(notification);
                    if (email != null) emailService.sendNotificationEmail(emailAddress, email);
                }
            }
        }

        if (channels.contains(NotificationChannel.WhatsApp)){
            var recipient = notification.getRecipient();
            preference = recipient.getWhatsAppPreference();
            if (preference == null) {
                log.warn("Skipping WhatsApp notification {} because recipient has no WhatsApp preference",
                        notification.getNotificationId());
            } else if (shouldSend(event, preference)) {
                String phoneNumber = recipient.getPhoneNumber();
                if (!StringUtils.hasText(phoneNumber)) {
                    log.warn("Skipping WhatsApp notification {} because recipient has no phone number",
                            notification.getNotificationId());
                } else {
                    WhatsAppTemplateMessage message = whatsAppChannelResolver.resolve(notification);
                    whatsAppService.sendTemplateMessage(phoneNumber, message);
                }
            }
        }

    }

    private Boolean shouldSend(NotificationEvent event, FixrUserNotificationPreference preference){
        if(event.mandatory() && preference.getIsSubscribed())
            return true;
        return  switch (event.defaultPriority().compare(preference.getPriority())){
            case 1, 0 -> true && preference.getIsSubscribed();
            default -> false;
        };
    }

    private NotificationEvent getEvent(String eventKey){
        try{
            return NotificationEvents.fromKey(eventKey);
        } catch (Exception e) {
            log.error("Failed to get notification event because {}", e.getLocalizedMessage(), e);
            throw new RuntimeException(e);
        }
    }
}
