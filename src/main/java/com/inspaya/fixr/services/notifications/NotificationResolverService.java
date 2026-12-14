package com.inspaya.fixr.services.notifications;

import com.inspaya.fixr.entities.FixrUserNotificationPreference;
import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import com.inspaya.fixr.enums.notification.events.NotificationEvent;
import com.inspaya.fixr.enums.notification.events.NotificationEvents;
import com.inspaya.fixr.services.notifications.channel_resolvers.InAppChannelResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class NotificationResolverService {

    private final InAppNotificationService inAppNotificationService;
    private final InAppChannelResolver inAppChannelResolver;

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

        }

        if (channels.contains(NotificationChannel.WhatsApp)){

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
