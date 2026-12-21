package com.inspaya.fixr.services.notifications.channel_resolvers;

import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.dtos.WhatsAppTemplateMessage;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.function.Function;

@Service
public class WhatsAppChannelResolver implements ChannelResolver<WhatsAppTemplateMessage> {
    private final Map<String, Function<Notification, WhatsAppTemplateMessage>> eventResolvers = Map.of();

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.WhatsApp;
    }

    @Override
    public Map<String, Function<Notification, WhatsAppTemplateMessage>> eventResolvers() {
        return eventResolvers;
    }
}
