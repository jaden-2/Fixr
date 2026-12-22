package com.inspaya.fixr.entities.notifications;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.inspaya.fixr.entities.FixrUser;
import com.inspaya.fixr.enums.notification.NotificationPriority;
import com.inspaya.fixr.enums.notification.NotificationSourceEntityType;
import com.inspaya.fixr.enums.notification.NotificationStatus;
import com.inspaya.fixr.enums.notification.NotificationCategory;
import com.inspaya.fixr.enums.notification.events.NotificationEvent;
import com.inspaya.fixr.services.notifications.NotificationSource;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.ZoneId;
import java.time.ZonedDateTime;

@NoArgsConstructor
@Getter
@Setter
@Inheritance(strategy = InheritanceType.JOINED)
@Entity
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    protected String notificationId;

    @ManyToOne
    @JsonIgnore
    protected FixrUser recipient;

    @JdbcTypeCode(value = SqlTypes.JSON)
    private Object payload;

    @Column(nullable = false)
    private String notificationEventKey;

    @Column(nullable = false)
    private NotificationSourceEntityType sourceEntityType;
    @Column(nullable = false)
    private String sourceEntityId;

    @Enumerated(EnumType.STRING)
    private NotificationStatus status;

    private ZonedDateTime scheduledFor;

    private Integer retryCount;
    private String lastError;

    protected ZonedDateTime sentAt;

    protected ZonedDateTime createdAt;

    @PrePersist
    private void setCreatedAt(){
        this.createdAt = ZonedDateTime.now(ZoneId.of("Africa/Lagos"));
    }

    public Notification(FixrUser recipient, NotificationEvent event, NotificationSource source){
        this.recipient = recipient;
        this.status = NotificationStatus.Scheduled;
        retryCount = 0;
        sourceEntityType = source.type();
        sourceEntityId = source.notificationSourceEntityId();
        notificationEventKey = event.key();
    }
}
