package com.paylink.notification.application;

import com.paylink.notification.domain.enums.NotificationChannel;
import com.paylink.notification.domain.enums.NotificationEventType;
import com.paylink.notification.domain.enums.NotificationStatus;
import com.paylink.notification.domain.model.Notification;
import com.paylink.notification.domain.model.NotificationTemplate;
import com.paylink.notification.domain.port.NotificationDataSource;
import com.paylink.notification.domain.port.NotificationDataSource.RecipientContacts;
import com.paylink.notification.domain.port.NotificationProvider;
import com.paylink.notification.domain.port.NotificationProvider.DeliveryRequest;
import com.paylink.notification.domain.service.NotificationRetryPolicy;
import com.paylink.notification.infrastructure.provider.SimulatedProviderClient;
import com.paylink.notification.infrastructure.persistence.NotificationEntity;
import com.paylink.notification.infrastructure.persistence.NotificationJpaRepository;
import com.paylink.notification.infrastructure.persistence.NotificationTemplateEntity;
import com.paylink.notification.infrastructure.persistence.NotificationTemplateJpaRepository;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.event.DomainEvent.PaymentOutcomeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Creates notifications when a payment completes or fails, sends them, and retries the ones that fail.
 *
 * Nothing here is wrapped in one big transaction on purpose: each database write is its own short
 * transaction, and the provider is called with no transaction open. So a slow or failing provider can
 * never hold a database lock or touch the payment (ADR-002, US #22 Scenario 3).
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationJpaRepository notificationRepository;
    private final NotificationTemplateJpaRepository templateRepository;
    private final NotificationDataSource dataSource;
    private final Map<NotificationChannel, NotificationProvider> providers = new EnumMap<>(NotificationChannel.class);
    private final NotificationRetryPolicy retryPolicy = new NotificationRetryPolicy(new Random());

    public NotificationService(
            NotificationJpaRepository notificationRepository,
            NotificationTemplateJpaRepository templateRepository,
            NotificationDataSource dataSource,
            List<NotificationProvider> providerList
    ) {
        this.notificationRepository = notificationRepository;
        this.templateRepository = templateRepository;
        this.dataSource = dataSource;
        for (NotificationProvider provider : providerList) {
            providers.put(provider.channel(), provider);
        }
    }

    /** Entry point for the listener: create the notifications for the outcome, then try to send each one. */
    public int handlePaymentOutcome(PaymentOutcomeEvent event) {
        List<UUID> created = createNotifications(event);
        for (UUID notificationId : created) {
            attemptDelivery(notificationId);
        }
        return created.size();
    }

    /**
     * Saves one PENDING notification per active template of the outcome. Returns the ids to send.
     * An UNKNOWN payment is not an outcome, so it never produces a notification (US #22 Scenario 5).
     */
    List<UUID> createNotifications(PaymentOutcomeEvent event) {
        NotificationEventType eventType = eventTypeFor(event.outcome());
        if (eventType == null || event.customerId() == null) {
            return List.of();
        }

        RecipientContacts contacts = dataSource.findContacts(event.customerId()).orElse(null);
        if (contacts == null) {
            log.warn("No contact details for customer {}; no notification for payment {}",
                    event.customerId(), event.paymentReference());
            return List.of();
        }

        String serviceName = dataSource.findServiceName(event.paymentId()).orElse("your bill");
        Map<String, String> values = new HashMap<>();
        values.put("amount", event.totalAmount().amount().toPlainString());
        values.put("service", serviceName);
        values.put("reference", event.paymentReference());
        values.put("reason", event.reason());

        Instant now = Instant.now();
        List<UUID> toSend = new ArrayList<>();
        for (NotificationTemplateEntity templateEntity : templateRepository.findByEventTypeAndActiveTrue(eventType)) {
            NotificationTemplate template = templateEntity.toDomain();
            if (notificationRepository.existsByPaymentIdAndTemplateId(event.paymentId(), template.templateId())) {
                continue; // duplicate event: this notification already exists
            }

            String body = template.render(values);
            String contact = contactFor(template.channel(), contacts, event.customerId());
            Notification notification = (contact == null || contact.isBlank())
                    ? Notification.undeliverable(event.paymentId(), event.customerId(), template.templateId(),
                            template.channel(), body, "No " + template.channel() + " contact on file", now)
                    : Notification.pending(event.paymentId(), event.customerId(), template.templateId(),
                            template.channel(), contact, body, now);

            try {
                notificationRepository.saveAndFlush(NotificationEntity.fromDomain(notification));
            } catch (DataIntegrityViolationException duplicate) {
                continue; // a concurrent duplicate event won the race (unique index on payment + template)
            }
            if (notification.getStatus() == NotificationStatus.PENDING) {
                toSend.add(notification.getNotificationId());
            }
        }
        return toSend;
    }

    /**
     * One delivery attempt. Any provider failure is caught and recorded on the notification only:
     * it never reaches the payment (US #22 Scenario 7). Returns true if the message was delivered.
     */
    public boolean attemptDelivery(UUID notificationId) {
        NotificationEntity entity = notificationRepository.findById(notificationId).orElse(null);
        if (entity == null) {
            return false;
        }
        Notification notification = entity.toDomain();
        if (!notification.canAttempt()) {
            return false;
        }

        boolean delivered;
        String failure = null;
        try {
            NotificationProvider provider = providers.get(notification.getChannel());
            if (provider == null) {
                throw new IllegalStateException("No provider for channel " + notification.getChannel());
            }
            provider.send(new DeliveryRequest(notification.getNotificationId(), notification.getUserId(),
                    notification.getRecipientContact(), notification.getMessageBody()));
            delivered = true;
        } catch (RuntimeException ex) {
            delivered = false;
            failure = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
        }

        Instant now = Instant.now();
        if (delivered) {
            notification.recordSuccess(now);
        } else {
            notification.recordFailure(failure, now, retryPolicy);
            log.warn("Notification {} ({}) failed on attempt {}: {}",
                    notificationId, notification.getChannel(), notification.getAttemptCount(), failure);
        }
        entity.applyState(notification);
        notificationRepository.save(entity);
        return delivered;
    }

    /** Called by the scheduler: sends every notification whose retry time has come. Returns how many were tried. */
    public int processDueNotifications(int batchSize) {
        List<UUID> dueIds = notificationRepository.findDueIds(
                Instant.now(),
                List.of(NotificationStatus.PENDING, NotificationStatus.FAILED),
                NotificationStatus.UNDELIVERED,
                PageRequest.of(0, batchSize));

        int attempted = 0;
        for (UUID id : dueIds) {
            try {
                attemptDelivery(id);
                attempted++;
            } catch (RuntimeException ex) {
                log.error("Retry of notification {} crashed", id, ex); // one bad row must not stop the others
            }
        }
        return attempted;
    }

    /** All notifications of one payment, oldest first (for support to see the delivery status). */
    public List<NotificationEntity> findByPayment(UUID paymentId) {
        return notificationRepository.findByPaymentIdOrderByCreatedAtAsc(paymentId);
    }

    public List<NotificationEntity> findByUser(UUID userId) {
        return notificationRepository.findTop50ByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<NotificationEntity> findRecent() {
        return notificationRepository.findTop50ByOrderByCreatedAtDesc();
    }

    public boolean isSmsOutageSimulated() {
        NotificationProvider sms = providers.get(NotificationChannel.SMS);
        return sms instanceof SimulatedProviderClient sim && sim.isSimulateFailure();
    }

    public boolean setSmsOutageSimulated(boolean down) {
        NotificationProvider sms = providers.get(NotificationChannel.SMS);
        if (sms instanceof SimulatedProviderClient sim) {
            sim.setSimulateFailure(down);
            return sim.isSimulateFailure();
        }
        return false;
    }

    private static NotificationEventType eventTypeFor(PaymentStatus outcome) {
        if (outcome == PaymentStatus.COMPLETED) {
            return NotificationEventType.PAYMENT_COMPLETED;
        }
        if (outcome == PaymentStatus.FAILED) {
            return NotificationEventType.PAYMENT_FAILED;
        }
        return null;
    }

    private static String contactFor(NotificationChannel channel, RecipientContacts contacts, UUID userId) {
        return switch (channel) {
            case SMS -> contacts.phoneNumber();
            case EMAIL -> contacts.email();
            case PUSH -> userId.toString(); // a push message is addressed to the user's device by user id
        };
    }
}
