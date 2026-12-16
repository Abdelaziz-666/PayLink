package com.paylink.notification.infrastructure.listener;

import com.paylink.notification.application.NotificationAsyncConfig;
import com.paylink.notification.application.NotificationService;
import com.paylink.shared.domain.event.DomainEvent.PaymentOutcomeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * In-process Observer listener used when RabbitMQ broker mode is disabled (e.g. standalone unit/integration tests).
 */
@Component
@ConditionalOnProperty(name = "paylink.messaging.broker-enabled", havingValue = "false", matchIfMissing = true)
public class PaymentEventNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventNotificationListener.class);

    private final NotificationService notificationService;

    public PaymentEventNotificationListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Async(NotificationAsyncConfig.EXECUTOR_NAME)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPaymentOutcome(PaymentOutcomeEvent event) {
        try {
            notificationService.handlePaymentOutcome(event);
        } catch (RuntimeException ex) {
            log.error("Could not process notifications for payment {}", event.paymentReference(), ex);
        }
    }
}