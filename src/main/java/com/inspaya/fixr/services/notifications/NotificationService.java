package com.inspaya.fixr.services.notifications;

import com.inspaya.fixr.entities.FixrUser;
import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.enums.notification.events.AccountEvent;
import com.inspaya.fixr.enums.notification.events.AuthEvent;
import com.inspaya.fixr.enums.notification.events.NotificationEvent;
import com.inspaya.fixr.enums.notification.events.ReportActivityEvent;
import com.inspaya.fixr.repositories.NotificationRepo;
import com.inspaya.fixr.services.Schedule;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.ZonedDateTime;
import java.util.Map;
import java.util.function.Function;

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

    @Async
    public void createAndSave(FixrUser recipient, ZonedDateTime scheduleFor, NotificationEvent event, NotificationSource source) {
        Notification notification = new Notification(recipient, event, source);
        notification.setScheduledFor(scheduleFor);
        save(notification);
    }
}
