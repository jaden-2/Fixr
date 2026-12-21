package com.inspaya.fixr.services.notifications;

import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.enums.notification.NotificationStatus;
import com.inspaya.fixr.repositories.NotificationRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationDispatchJob {
    private static final int BATCH_SIZE = 100;

    private final NotificationRepo notificationRepo;
    private final NotificationResolverService resolverService;

    @Scheduled(fixedDelayString = "${fixr.notifications.dispatch-interval-ms:1000}")
    @Transactional
    public void dispatchDueNotifications() {
        List<Notification> due = notificationRepo.findAllByStatusAndScheduledForLessThanEqualOrderByScheduledForAsc(
                NotificationStatus.Scheduled,
                ZonedDateTime.now(ZoneId.of("Africa/Lagos")),
                PageRequest.of(0, BATCH_SIZE));

        for (Notification notification : due) {
            try {
                resolverService.resolve(notification);
                notification.setStatus(NotificationStatus.Sent);
                notification.setSentAt(ZonedDateTime.now(ZoneId.of("Africa/Lagos")));
                notification.setLastError(null);
            } catch (Exception e) {
                notification.setStatus(NotificationStatus.Failed);
                notification.setRetryCount(notification.getRetryCount() == null ? 1 : notification.getRetryCount() + 1);
                notification.setLastError(e.getMessage());
                log.error("Failed to dispatch notification {}", notification.getNotificationId(), e);
            }
        }
        notificationRepo.saveAll(due);
    }
}
