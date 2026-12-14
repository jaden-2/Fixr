package com.inspaya.fixr.repositories;

import com.inspaya.fixr.entities.notifications.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepo extends JpaRepository<Notification, String> {
}
