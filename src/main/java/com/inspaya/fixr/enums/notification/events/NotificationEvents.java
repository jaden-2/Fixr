package com.inspaya.fixr.enums.notification.events;

import com.inspaya.fixr.enums.notification.NotificationCategory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class NotificationEvents {
    private final static Map<String, NotificationEvent> eventMap = new HashMap<>();

    static {
        for (AuthEvent e: AuthEvent.values()) eventMap.put(e.key(), e);
        for (ReportActivityEvent e: ReportActivityEvent.values()) eventMap.put(e.key(), e);
        for (AccountEvent e: AccountEvent.values()) eventMap.put(e.key(), e);

    }

    public static NotificationEvent fromKey(String key){
        NotificationEvent e = eventMap.get(key);
        if(e==null) throw new IllegalArgumentException("Unknown event: "+ key);
        return e;
    }

    public static List<NotificationEvent> listNotificationEventByCategory(NotificationCategory category){
        return eventMap.values().stream().filter(e-> e.category() == category).toList();
    }
}
