package com.inspaya.fixr.repositories;

import com.inspaya.fixr.entities.notifications.Notification;
import com.inspaya.fixr.enums.notification.NotificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepo extends JpaRepository<Notification, String> {
    List<Notification> findAllByStatusAndScheduledForLessThanEqualOrderByScheduledForAsc(
            NotificationStatus status, ZonedDateTime scheduledFor, Pageable pageable);

    Page<Notification> findAllByRecipient_UserIdAndNotificationEventKeyInAndStatusInOrderByCreatedAtDesc(
            UUID userId, Collection<String> notificationEventKeys, Collection<NotificationStatus> statuses,
            Pageable pageable);

    Optional<Notification> findByNotificationIdAndRecipient_UserId(String notificationId, UUID userId);
}
