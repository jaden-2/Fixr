package com.inspaya.fixr.services.notifications;

import com.inspaya.fixr.entities.FixrUser;
import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.dtos.InAppNotificationHistoryItem;
import com.inspaya.fixr.dtos.NotificationPayload;
import com.inspaya.fixr.enums.notification.NotificationStatus;
import com.inspaya.fixr.exceptions.EntityNotFoundException;
import com.inspaya.fixr.repositories.NotificationRepo;
import com.inspaya.fixr.security.details.FixrUserSecurityDetail;
import com.inspaya.fixr.services.notifications.channel_resolvers.InAppChannelResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.web.PagedModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.List;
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
    private final NotificationRepo notificationRepo;
    private final InAppChannelResolver channelResolver;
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

    @Transactional(readOnly = true)
    public PagedModel<InAppNotificationHistoryItem> getInAppNotifications(FixrUser user, Pageable pageable) {
        List<String> inAppEventKeys = channelResolver.eventResolvers().keySet().stream().toList();
        Page<InAppNotificationHistoryItem> page = notificationRepo
                .findAllByRecipient_UserIdAndNotificationEventKeyInAndStatusInOrderByCreatedAtDesc(
                        user.getUserId(), inAppEventKeys,
                        List.of(NotificationStatus.Sent, NotificationStatus.Delivered, NotificationStatus.Read,
                                NotificationStatus.Failed),
                        pageable)
                .map(this::toHistoryItem);
        return new PagedModel<>(page);
    }

    @Transactional
    public void markAsRead(FixrUser user, String notificationId) {
        Notification notification = notificationRepo.findByNotificationIdAndRecipient_UserId(
                        notificationId, user.getUserId())
                .orElseThrow(() -> new EntityNotFoundException("Notification not found"));
        if (!channelResolver.eventResolvers().containsKey(notification.getNotificationEventKey())) {
            throw new EntityNotFoundException("In-app notification not found");
        }
        notification.setStatus(NotificationStatus.Read);
        notificationRepo.save(notification);
    }

    private InAppNotificationHistoryItem toHistoryItem(Notification notification) {
        String json = channelResolver.resolve(notification);
        try {
            NotificationPayload payload = mapper.readValue(json, NotificationPayload.class);
            return new InAppNotificationHistoryItem(notification.getNotificationId(), notification.getStatus(),
                    payload, notification.getCreatedAt(), notification.getSentAt());
        } catch (Exception e) {
            throw new IllegalStateException("Could not read in-app notification " + notification.getNotificationId(), e);
        }
    }
}
