package com.inspaya.fixr.services.notifications;

import com.inspaya.fixr.entities.FixrUser;
import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.enums.notification.events.NotificationEvent;
import com.inspaya.fixr.repositories.NotificationRepo;
import com.inspaya.fixr.services.Schedule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.ZonedDateTime;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepo repo;

    public record NotificationArgument(
            FixrUser recipient, NotificationEvent event, NotificationSource source
    ) {}


    private Notification save(Notification notification){
        return repo.save(notification);
    }

    public void createAndSave(FixrUser recipient, ZonedDateTime scheduleFor, NotificationEvent event, NotificationSource source) {
        createAndSave(recipient, scheduleFor, event, source, null);
    }

    public void createAndSave(FixrUser recipient, ZonedDateTime scheduleFor, NotificationEvent event,
                              NotificationSource source, Object payload) {
        Notification notification = new Notification(recipient, event, source);
        notification.setScheduledFor(scheduleFor);
        notification.setPayload(payload);
        save(notification);
    }
}
