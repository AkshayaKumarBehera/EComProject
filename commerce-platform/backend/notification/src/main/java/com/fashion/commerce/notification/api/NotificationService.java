package com.fashion.commerce.notification.api;

public interface NotificationService {

    /** Sends and records the attempt, whatever the outcome. */
    void send(NotificationRequest request);
}
