package com.inspaya.fixr.entities;

import com.inspaya.fixr.enums.notification.NotificationPriority;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
public class FixrUserNotificationPreference {
    @Column(nullable = false)
    private Boolean isSubscribed;
    private NotificationPriority priority;

    public FixrUserNotificationPreference(){
        isSubscribed = true;
        priority = NotificationPriority.Medium;
    }

    public static FixrUserNotificationPreference unsubscribed(NotificationPriority priority){
        var preference = new FixrUserNotificationPreference();
        preference.isSubscribed = false;
        preference.priority = priority;
        return preference;
    }

    public void unsubscribe(){
        this.isSubscribed = false;
    }
    public void subscribe(){
        this.isSubscribed = true;
    }
    public void updatePriority(NotificationPriority priority){
        this.priority = priority;
    }
}
