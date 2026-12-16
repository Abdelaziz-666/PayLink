package com.paylink.notification.infrastructure.listener;

import com.paylink.notification.application.NotificationService;
import com.paylink.shared.domain.event.DomainEvent.PaymentOutcomeEvent;
import com.paylink.shared.infrastructure.messaging.RabbitMessagingConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * RabbitMQ consumer for Notifications module (Phase 2 event-driven evolution).
 */
@Component
@ConditionalOnProperty(name = "paylink.messaging.broker-enabled", havingValue = "true")
public class RabbitNotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(RabbitNotificationConsumer.class);

    private final NotificationService notificationService;

    public RabbitNotificationConsumer(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = RabbitMessagingConfig.NOTIFICATIONS_QUEUE)
    public void onPaymentOutcome(PaymentOutcomeEvent event) {
        try {
            int created = notificationService.handlePaymentOutcome(event);
            log.info("RabbitMQ notification consumer processed {} notifications for payment {}",
                    created, event.paymentReference());
        } catch (RuntimeException ex) {
            log.error("RabbitMQ notification consumer failed for payment {}", event.paymentReference(), ex);
        }
    }
}