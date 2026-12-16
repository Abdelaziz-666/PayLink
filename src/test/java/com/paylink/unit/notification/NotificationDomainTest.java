package com.paylink.unit.notification;

import com.paylink.notification.domain.enums.NotificationChannel;
import com.paylink.notification.domain.enums.NotificationEventType;
import com.paylink.notification.domain.enums.NotificationStatus;
import com.paylink.notification.domain.model.Notification;
import com.paylink.notification.domain.model.NotificationTemplate;
import com.paylink.notification.domain.service.NotificationRetryPolicy;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationDomainTest {

    private final NotificationRetryPolicy policy = new NotificationRetryPolicy(new Random(42L));

    @Test
    void retryPolicyReturnsConfiguredBackoffDelaysAndRecoveryJitter() {
        assertThat(policy.retryDelay(1)).isEqualTo(Duration.ofMinutes(1));
        assertThat(policy.retryDelay(2)).isEqualTo(Duration.ofMinutes(5));
        assertThat(policy.retryDelay(3)).isEqualTo(Duration.ofMinutes(15));

        assertThatThrownBy(() -> policy.retryDelay(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> policy.retryDelay(4)).isInstanceOf(IllegalArgumentException.class);

        Instant now = Instant.parse("2026-12-16T10:00:00Z");
        Instant recoveryAt = policy.nextRecoveryTime(now);
        assertThat(recoveryAt).isAfterOrEqualTo(now.plus(Duration.ofMinutes(30)));
        assertThat(recoveryAt).isBeforeOrEqualTo(now.plus(Duration.ofMinutes(40)));
    }

    @Test
    void notificationTransitionsThroughThreeRetriesToUndeliveredAndRecoveryQueue() {
        Instant t0 = Instant.parse("2026-12-16T10:00:00Z");
        Notification notification = Notification.pending(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                NotificationChannel.SMS, "01012345678", "Payment confirmed", t0
        );

        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(notification.canAttempt()).isTrue();
        assertThat(notification.getAttemptCount()).isZero();

        // Initial attempt fails -> retry 1 in 1 min
        notification.recordFailure("SMS timeout 1", t0.plusSeconds(1), policy);
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(notification.getAttemptCount()).isEqualTo(1);
        assertThat(notification.getNextRetryAt()).isEqualTo(t0.plusSeconds(1).plus(Duration.ofMinutes(1)));
        assertThat(notification.isInRecoveryQueue()).isFalse();

        // Retry 1 fails -> retry 2 in 5 min
        notification.recordFailure("SMS timeout 2", t0.plusSeconds(61), policy);
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(notification.getAttemptCount()).isEqualTo(2);

        // Retry 2 fails -> retry 3 in 15 min
        notification.recordFailure("SMS timeout 3", t0.plusSeconds(361), policy);
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(notification.getAttemptCount()).isEqualTo(3);

        // Retry 3 fails -> UNDELIVERED + queued for recovery
        notification.recordFailure("SMS timeout 4", t0.plusSeconds(1261), policy);
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.UNDELIVERED);
        assertThat(notification.getAttemptCount()).isEqualTo(4);
        assertThat(notification.isInRecoveryQueue()).isTrue();
        assertThat(notification.canAttempt()).isTrue();
        assertThat(notification.getFailureReason()).isEqualTo("SMS timeout 4");

        // Exhaust all 5 recovery attempts
        Instant cursor = t0.plusSeconds(4000);
        for (int i = 1; i <= NotificationRetryPolicy.MAX_RECOVERY_ATTEMPTS; i++) {
            notification.recordFailure("Recovery fail " + i, cursor.plusSeconds(i * 60L), policy);
        }
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.UNDELIVERED);
        assertThat(notification.isInRecoveryQueue()).isFalse();
        assertThat(notification.getNextRetryAt()).isNull();
        assertThat(notification.canAttempt()).isFalse();
    }

    @Test
    void notificationRecoveringOnRetryTransitionsToSentAndStopsRetrying() {
        Instant t0 = Instant.parse("2026-12-16T10:00:00Z");
        Notification notification = Notification.pending(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                NotificationChannel.EMAIL, "user@paylink.eg", "Receipt", t0
        );

        notification.recordFailure("Transient SMTP error", t0.plusSeconds(5), policy);
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.FAILED);

        notification.recordSuccess(t0.plusSeconds(70));
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(notification.getAttemptCount()).isEqualTo(2);
        assertThat(notification.getSentAt()).isEqualTo(t0.plusSeconds(70));
        assertThat(notification.getNextRetryAt()).isNull();
        assertThat(notification.getFailureReason()).isNull();
        assertThat(notification.isInRecoveryQueue()).isFalse();
        assertThat(notification.canAttempt()).isFalse();
    }

    @Test
    void undeliverableNotificationCannotBeAttempted() {
        Instant now = Instant.now();
        Notification notification = Notification.undeliverable(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                NotificationChannel.SMS, "Body", "No phone number", now
        );

        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.UNDELIVERED);
        assertThat(notification.canAttempt()).isFalse();
        assertThat(notification.getRecipientContact()).isNull();
        assertThat(notification.getFailureReason()).isEqualTo("No phone number");
    }

    @Test
    void templateRendersPlaceholdersAndReplacesNullsWithEmptyString() {
        NotificationTemplate template = new NotificationTemplate(
                UUID.randomUUID(),
                NotificationChannel.SMS,
                NotificationEventType.PAYMENT_COMPLETED,
                "Paid {{amount}} EGP for {{service}} (Ref: {{reference}}). Note: {{reason}}",
                true
        );

        Map<String, String> values = new HashMap<>();
        values.put("amount", "352.50");
        values.put("service", "Electricity Bill");
        values.put("reference", "PAY-123");
        values.put("reason", null);

        assertThat(template.render(values))
                .isEqualTo("Paid 352.50 EGP for Electricity Bill (Ref: PAY-123). Note: ");
    }
}