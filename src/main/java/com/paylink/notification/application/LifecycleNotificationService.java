package com.paylink.notification.application;

import com.paylink.notification.domain.enums.NotificationChannel;
import com.paylink.notification.domain.enums.NotificationEventType;
import com.paylink.notification.domain.enums.NotificationStatus;
import com.paylink.notification.domain.model.Notification;
import com.paylink.notification.domain.model.NotificationTemplate;
import com.paylink.notification.domain.port.NotificationDataSource;
import com.paylink.notification.domain.port.NotificationDataSource.RecipientContacts;
import com.paylink.notification.infrastructure.persistence.NotificationEntity;
import com.paylink.notification.infrastructure.persistence.NotificationJpaRepository;
import com.paylink.notification.infrastructure.persistence.NotificationTemplateEntity;
import com.paylink.notification.infrastructure.persistence.NotificationTemplateJpaRepository;
import com.paylink.shared.domain.event.DomainEvent.AccountBlockStatusChangedEvent;
import com.paylink.shared.domain.event.DomainEvent.AccountUpgradedEvent;
import com.paylink.shared.domain.event.DomainEvent.RefundOutcomeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class LifecycleNotificationService {

    private static final Logger log = LoggerFactory.getLogger(LifecycleNotificationService.class);

    private final NotificationJpaRepository notificationRepository;
    private final NotificationTemplateJpaRepository templateRepository;
    private final NotificationDataSource dataSource;
    private final NotificationService notificationService;

    public LifecycleNotificationService(
            NotificationJpaRepository notificationRepository,
            NotificationTemplateJpaRepository templateRepository,
            NotificationDataSource dataSource,
            NotificationService notificationService
    ) {
        this.notificationRepository = notificationRepository;
        this.templateRepository = templateRepository;
        this.dataSource = dataSource;
        this.notificationService = notificationService;
    }

    public int handleRefundOutcome(RefundOutcomeEvent event) {
        NotificationEventType type = event.approved()
                ? NotificationEventType.REFUND_APPROVED
                : NotificationEventType.REFUND_REJECTED;
        Map<String, String> values = new HashMap<>();
        values.put("amount", event.refundAmount().amount().toPlainString());
        values.put("reference", event.paymentReference());
        values.put("reason", event.reason());
        return dispatch(type, event.paymentId(), event.customerId(), values);
    }

    public int handleAccountUpgraded(AccountUpgradedEvent event) {
        Map<String, String> values = new HashMap<>();
        values.put("tier", event.newTier());
        values.put("limit", event.newDailyLimit().amount().toPlainString());
        values.put("reason", event.reason());
        return dispatch(NotificationEventType.ACCOUNT_UPGRADED, null, event.customerId(), values);
    }

    public int handleAccountBlockStatusChanged(AccountBlockStatusChangedEvent event) {
        NotificationEventType type = event.blocked()
                ? NotificationEventType.ACCOUNT_BLOCKED
                : NotificationEventType.ACCOUNT_UNBLOCKED;
        Map<String, String> values = new HashMap<>();
        values.put("trigger", event.triggerType());
        values.put("reason", event.reason());
        return dispatch(type, null, event.userId(), values);
    }

    private int dispatch(NotificationEventType eventType, UUID paymentId, UUID userId, Map<String, String> values) {
        if (userId == null) {
            return 0;
        }
        RecipientContacts contacts = dataSource.findContacts(userId).orElse(null);
        if (contacts == null) {
            log.warn("No contact details for user {}; skipping {} notification", userId, eventType);
            return 0;
        }

        Instant now = Instant.now();
        List<UUID> toSend = new ArrayList<>();
        for (NotificationTemplateEntity templateEntity : templateRepository.findByEventTypeAndActiveTrue(eventType)) {
            NotificationTemplate template = templateEntity.toDomain();
            String body = template.render(values);
            String contact = switch (template.channel()) {
                case SMS -> contacts.phoneNumber();
                case EMAIL -> contacts.email();
                case PUSH -> userId.toString();
            };
            Notification notification = (contact == null || contact.isBlank())
                    ? Notification.undeliverable(paymentId, userId, template.templateId(),
                            template.channel(), body, "No " + template.channel() + " contact on file", now)
                    : Notification.pending(paymentId, userId, template.templateId(),
                            template.channel(), contact, body, now);

            notificationRepository.saveAndFlush(NotificationEntity.fromDomain(notification));
            if (notification.getStatus() == NotificationStatus.PENDING) {
                toSend.add(notification.getNotificationId());
            }
        }
        for (UUID notificationId : toSend) {
            notificationService.attemptDelivery(notificationId);
        }
        return toSend.size();
    }
}