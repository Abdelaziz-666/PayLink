package com.paylink.notification.domain.port;

import com.paylink.notification.domain.enums.NotificationChannel;

import java.util.UUID;

/** One external provider (SMS, email or push gateway). Any exception it throws counts as a failed attempt. */
public interface NotificationProvider {

    NotificationChannel channel();

    void send(DeliveryRequest request);

    /**
     * recipientContact is the phone number (SMS), the email address (EMAIL) or the user id (PUSH).
     */
    record DeliveryRequest(UUID notificationId, UUID userId, String recipientContact, String body) {}
}
