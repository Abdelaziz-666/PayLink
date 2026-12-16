package com.paylink.shared.infrastructure.messaging;

import com.paylink.shared.domain.event.DomainEvent.PaymentOutcomeEvent;
import com.paylink.shared.domain.event.DomainEvent.ReconciliationCompletedEvent;
import com.paylink.shared.domain.event.DomainEvent.ReconciliationRequestedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Bridges committed domain events to RabbitMQ after PostgreSQL commit so broker hiccups
 * never roll back financial transactions.
 */
@Component
@ConditionalOnProperty(name = "paylink.messaging.broker-enabled", havingValue = "true")
public class RabbitEventBridge {

    private static final Logger log = LoggerFactory.getLogger(RabbitEventBridge.class);

    private final AmqpTemplate amqpTemplate;

    public RabbitEventBridge(AmqpTemplate amqpTemplate) {
        this.amqpTemplate = amqpTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPaymentOutcome(PaymentOutcomeEvent event) {
        publishSafely(RabbitMessagingConfig.ROUTING_PAYMENT_OUTCOME, event, event.paymentReference());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onReconciliationRequested(ReconciliationRequestedEvent event) {
        publishSafely(RabbitMessagingConfig.ROUTING_RECON_REQUESTED, event, event.fileName());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onReconciliationCompleted(ReconciliationCompletedEvent event) {
        publishSafely(RabbitMessagingConfig.ROUTING_RECON_COMPLETED, event, String.valueOf(event.reportId()));
    }

    private void publishSafely(String routingKey, Object payload, String correlationRef) {
        try {
            amqpTemplate.convertAndSend(RabbitMessagingConfig.EVENTS_EXCHANGE, routingKey, payload);
            log.info("Published RabbitMQ event [{}] for ref={}", routingKey, correlationRef);
        } catch (RuntimeException ex) {
            log.error("Failed to publish RabbitMQ event [{}] for ref={}", routingKey, correlationRef, ex);
        }
    }
}