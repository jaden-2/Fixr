package com.inspaya.fixr.enums.notification;

public enum NotificationPriority {
    Low(30), Medium(60), High(100);

    private final int weight;

    NotificationPriority(int weight){
        this.weight = weight;
    }

    public int compare(NotificationPriority priority){
        return Integer.compare(this.weight, priority.weight); // Equals
    }
}
