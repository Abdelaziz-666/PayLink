package com.paylink.notification.api.dto;

import com.paylink.notification.domain.enums.NotificationChannel;
import com.paylink.notification.domain.enums.NotificationStatus;
import com.paylink.notification.infrastructure.persistence.NotificationEntity;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID notificationId,
        UUID paymentId,
        NotificationChannel channel,
        String recipientContact,
        String messageBody,
        NotificationStatus deliveryStatus,
        int attemptCount,
        boolean inRecoveryQueue,
        Instant createdAt,
        Instant lastAttemptAt,
        Instant nextRetryAt,
        Instant sentAt,
        String failureReason
) {
    public static NotificationResponse from(NotificationEntity e) {
        return new NotificationResponse(
                e.getNotificationId(), e.getPaymentId(), e.getChannel(),
                e.getRecipientContact(), e.getMessageBody(), e.getDeliveryStatus(),
                e.getAttemptCount(), e.isInRecoveryQueue(), e.getCreatedAt(), e.getLastAttemptAt(),
                e.getNextRetryAt(), e.getSentAt(), e.getFailureReason()
        );
    }
}