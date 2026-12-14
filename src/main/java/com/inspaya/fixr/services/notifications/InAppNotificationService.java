package com.inspaya.fixr.services.notifications;

import com.inspaya.fixr.entities.FixrUser;
import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.enums.notification.events.NotificationEvent;
import com.inspaya.fixr.security.details.FixrUserSecurityDetail;
import com.inspaya.fixr.services.Schedule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.web.PagedModel;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
/**
 * @apiNote In app notification service handles the creation and publishing of In-app notifications.
 * Notifications are dispatched via server side events (SSE)
 * Notifications creation should be triggered by the responsible events, however, publishing a notification would be resolved by a scheduler and notification resolver.
 * */
public class InAppNotificationService {
    private final JsonMapper mapper;
    private final NotificationService service;
    private final ConcurrentHashMap<String, SseEmitter> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(FixrUserSecurityDetail detail){
        SseEmitter emitter = new SseEmitter(0L);
        emitters.put(detail.getUsername(), emitter);

        Runnable cleanup = ()-> emitters.remove(detail.getUsername(), emitter);

        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e-> cleanup.run());
        return emitter;
    }

    /**
     * Called after notification has been resolved, should not be called directly by triggering event
     * @param formatedData JSON formatted event for frontend to render*/
    public void publish(Notification notification, String formatedData)  {
        FixrUser user = notification.getRecipient();

        if(!user.getInAppPreference().getIsSubscribed())
            return;

        String username = user.getUsername();
        SseEmitter emitter = emitters.getOrDefault(username, null);

        if(emitter == null)
            return;

        var payload = SseEmitter.event()
                .data(formatedData, MediaType.APPLICATION_JSON)
                .name(notification.getNotificationEventKey())
                .id(notification.getNotificationId())
                .build();
        try{
            emitter.send(payload);
        } catch (IOException e) {
            log.error("Failed to send SSR event because {}", e.getLocalizedMessage(), e);
        }
    }

    public PagedModel<Void> getInAppNotifications(){
        return null;
    }
}
