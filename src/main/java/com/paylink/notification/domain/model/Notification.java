package com.paylink.notification.domain.model;

import com.paylink.notification.domain.enums.NotificationChannel;
import com.paylink.notification.domain.enums.NotificationStatus;
import com.paylink.notification.domain.service.NotificationRetryPolicy;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * One notification to one person on one channel, with its own delivery status and retry counters.
 * It never touches the payment: only this object's delivery fields change (US #23 Scenarios 6 to 8).
 */
public class Notification {

    /** A PENDING notification that never got its first attempt (for example a crash) is picked up after this delay. */
    private static final Duration FIRST_ATTEMPT_SAFETY_NET = Duration.ofMinutes(1);

    private final UUID notificationId;
    private final UUID paymentId;
    private final UUID userId;
    private final UUID templateId;
    private final NotificationChannel channel;
    private final String recipientContact;
    private final String messageBody;
    private final Instant createdAt;

    private NotificationStatus status;
    private int attemptCount;
    private boolean inRecoveryQueue;
    private Instant lastAttemptAt;
    private Instant nextRetryAt;
    private Instant sentAt;
    private String failureReason;

    public Notification(
            UUID notificationId, UUID paymentId, UUID userId, UUID templateId, NotificationChannel channel,
            String recipientContact, String messageBody, NotificationStatus status, int attemptCount,
            boolean inRecoveryQueue, Instant createdAt, Instant lastAttemptAt, Instant nextRetryAt,
            Instant sentAt, String failureReason
    ) {
        this.notificationId = Objects.requireNonNull(notificationId);
        this.paymentId = Objects.requireNonNull(paymentId);
        this.userId = userId;
        this.templateId = Objects.requireNonNull(templateId);
        this.channel = Objects.requireNonNull(channel);
        this.recipientContact = recipientContact;
        this.messageBody = Objects.requireNonNull(messageBody);
        this.status = Objects.requireNonNull(status);
        this.attemptCount = attemptCount;
        this.inRecoveryQueue = inRecoveryQueue;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.lastAttemptAt = lastAttemptAt;
        this.nextRetryAt = nextRetryAt;
        this.sentAt = sentAt;
        this.failureReason = failureReason;
    }

    /** A new notification waiting for its first delivery attempt. */
    public static Notification pending(
            UUID paymentId, UUID userId, UUID templateId, NotificationChannel channel,
            String recipientContact, String messageBody, Instant now
    ) {
        return new Notification(UUID.randomUUID(), paymentId, userId, templateId, channel, recipientContact,
                messageBody, NotificationStatus.PENDING, 0, false, now, null,
                now.plus(FIRST_ATTEMPT_SAFETY_NET), null, null);
    }

    /** A notification that can never be sent (for example no phone number). Kept so the payment still has a record. */
    public static Notification undeliverable(
            UUID paymentId, UUID userId, UUID templateId, NotificationChannel channel,
            String messageBody, String reason, Instant now
    ) {
        return new Notification(UUID.randomUUID(), paymentId, userId, templateId, channel, null,
                messageBody, NotificationStatus.UNDELIVERED, 0, false, now, null, null, null, reason);
    }

    /** True while another delivery attempt is allowed (retrying, or waiting in the recovery queue). */
    public boolean canAttempt() {
        return status == NotificationStatus.PENDING
                || status == NotificationStatus.FAILED
                || (status == NotificationStatus.UNDELIVERED && inRecoveryQueue);
    }

    public void recordSuccess(Instant now) {
        attemptCount++;
        lastAttemptAt = now;
        sentAt = now;
        status = NotificationStatus.SENT;
        nextRetryAt = null;
        inRecoveryQueue = false;
        failureReason = null;
    }

    public void recordFailure(String reason, Instant now, NotificationRetryPolicy policy) {
        attemptCount++;
        lastAttemptAt = now;
        failureReason = reason;

        if (status == NotificationStatus.UNDELIVERED) {
            // A recovery attempt failed: try again later, up to a limit.
            int recoveryAttempts = attemptCount - (1 + NotificationRetryPolicy.MAX_RETRIES);
            if (recoveryAttempts < NotificationRetryPolicy.MAX_RECOVERY_ATTEMPTS) {
                inRecoveryQueue = true;
                nextRetryAt = policy.nextRecoveryTime(now);
            } else {
                inRecoveryQueue = false;
                nextRetryAt = null;
            }
            return;
        }

        int retriesDone = attemptCount - 1;
        if (retriesDone < NotificationRetryPolicy.MAX_RETRIES) {
            status = NotificationStatus.FAILED;
            nextRetryAt = now.plus(policy.retryDelay(retriesDone + 1));
        } else {
            status = NotificationStatus.UNDELIVERED;
            inRecoveryQueue = true;
            nextRetryAt = policy.nextRecoveryTime(now);
        }
    }

    public UUID getNotificationId() { return notificationId; }
    public UUID getPaymentId() { return paymentId; }
    public UUID getUserId() { return userId; }
    public UUID getTemplateId() { return templateId; }
    public NotificationChannel getChannel() { return channel; }
    public String getRecipientContact() { return recipientContact; }
    public String getMessageBody() { return messageBody; }
    public Instant getCreatedAt() { return createdAt; }
    public NotificationStatus getStatus() { return status; }
    public int getAttemptCount() { return attemptCount; }
    public boolean isInRecoveryQueue() { return inRecoveryQueue; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public Instant getNextRetryAt() { return nextRetryAt; }
    public Instant getSentAt() { return sentAt; }
    public String getFailureReason() { return failureReason; }
}
