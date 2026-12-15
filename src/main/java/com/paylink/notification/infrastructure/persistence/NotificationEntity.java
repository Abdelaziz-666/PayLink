package com.paylink.notification.infrastructure.persistence;

import com.paylink.notification.domain.enums.NotificationChannel;
import com.paylink.notification.domain.enums.NotificationStatus;
import com.paylink.notification.domain.model.Notification;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Maps the notifications table (V5). The delivery rules live in the Notification domain class. */
@Entity
@Table(name = "notifications")
public class NotificationEntity {

    @Id
    @Column(name = "notification_id", nullable = false, updatable = false)
    private UUID notificationId;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(name = "template_id", nullable = false, updatable = false)
    private UUID templateId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, updatable = false, length = 20)
    private NotificationChannel channel;

    @Column(name = "recipient_contact", updatable = false, length = 255)
    private String recipientContact;

    @Column(name = "message_body", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String messageBody;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 20)
    private NotificationStatus deliveryStatus;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "in_recovery_queue", nullable = false)
    private boolean inRecoveryQueue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    protected NotificationEntity() {
    }

    public static NotificationEntity fromDomain(Notification n) {
        NotificationEntity e = new NotificationEntity();
        e.notificationId = n.getNotificationId();
        e.paymentId = n.getPaymentId();
        e.userId = n.getUserId();
        e.templateId = n.getTemplateId();
        e.channel = n.getChannel();
        e.recipientContact = n.getRecipientContact();
        e.messageBody = n.getMessageBody();
        e.createdAt = n.getCreatedAt();
        e.applyState(n);
        return e;
    }

    /** Copies only the fields that change during delivery. */
    public void applyState(Notification n) {
        this.deliveryStatus = n.getStatus();
        this.attemptCount = n.getAttemptCount();
        this.inRecoveryQueue = n.isInRecoveryQueue();
        this.lastAttemptAt = n.getLastAttemptAt();
        this.nextRetryAt = n.getNextRetryAt();
        this.sentAt = n.getSentAt();
        this.failureReason = n.getFailureReason();
    }

    public Notification toDomain() {
        return new Notification(notificationId, paymentId, userId, templateId, channel, recipientContact,
                messageBody, deliveryStatus, attemptCount, inRecoveryQueue, createdAt, lastAttemptAt,
                nextRetryAt, sentAt, failureReason);
    }

    public UUID getNotificationId() { return notificationId; }
    public UUID getPaymentId() { return paymentId; }
    public UUID getUserId() { return userId; }
    public NotificationChannel getChannel() { return channel; }
    public String getRecipientContact() { return recipientContact; }
    public String getMessageBody() { return messageBody; }
    public NotificationStatus getDeliveryStatus() { return deliveryStatus; }
    public int getAttemptCount() { return attemptCount; }
    public boolean isInRecoveryQueue() { return inRecoveryQueue; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public Instant getNextRetryAt() { return nextRetryAt; }
    public Instant getSentAt() { return sentAt; }
    public String getFailureReason() { return failureReason; }
}
