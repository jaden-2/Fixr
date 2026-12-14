package com.inspaya.fixr.services.notifications.channel_resolvers;

import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import com.inspaya.fixr.enums.notification.events.NotificationEvent;
import com.inspaya.fixr.enums.notification.events.NotificationEvents;

import java.util.Map;
import java.util.function.Function;

public interface ChannelResolver<T> {
    NotificationChannel channel();

    Map<String, Function<Notification, T>> eventResolvers();

    default T resolve(Notification notification) {
        NotificationEvent event = NotificationEvents.fromKey(notification.getNotificationEventKey());
        if (!event.defaultChannels().contains(channel())) {
            throw new UnsupportedOperationException(
                    "Event " + event.key() + " is not enabled for channel " + channel());
        }

        Function<Notification, T> resolver = eventResolvers().get(event.key());
        if (resolver == null) {
            throw new IllegalStateException(
                    "No resolver registered for event " + event.key() + " on channel " + channel());
        }
        return resolver.apply(notification);
    }
}
