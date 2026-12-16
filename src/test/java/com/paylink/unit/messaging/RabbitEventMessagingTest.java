package com.paylink.unit.messaging;

import com.paylink.notification.application.NotificationService;
import com.paylink.notification.infrastructure.listener.RabbitNotificationConsumer;
import com.paylink.reconciliation.application.ReconciliationService;
import com.paylink.reconciliation.application.ReconciliationService.ReconcileSettlementCommand;
import com.paylink.reconciliation.application.ReconciliationService.ReconciliationReportDetails;
import com.paylink.reconciliation.infrastructure.listener.RabbitReconciliationConsumer;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.event.DomainEvent.PaymentOutcomeEvent;
import com.paylink.shared.domain.event.DomainEvent.ReconciliationCompletedEvent;
import com.paylink.shared.domain.event.DomainEvent.ReconciliationRequestedEvent;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.infrastructure.messaging.RabbitEventBridge;
import com.paylink.shared.infrastructure.messaging.RabbitMessagingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RabbitEventMessagingTest {

    @Test
    void bridgePublishesPaymentAndReconciliationEventsToTopicExchange() {
        AmqpTemplate template = mock(AmqpTemplate.class);
        RabbitEventBridge bridge = new RabbitEventBridge(template);

        PaymentOutcomeEvent paymentEvent = new PaymentOutcomeEvent(
                UUID.randomUUID(), "PAY-RABBIT-1", UUID.randomUUID(),
                PaymentStatus.COMPLETED, Money.ofEgp("352.50"), "Confirmed", Instant.now()
        );
        ReconciliationRequestedEvent reqEvent = new ReconciliationRequestedEvent(
                null, "NETCO", "NETCO_2026-12-16.csv", LocalDate.of(2026, 12, 16),
                true, "payment_reference,biller_tx_ref,amount_egp,status\n", null, Instant.now()
        );
        ReconciliationCompletedEvent doneEvent = new ReconciliationCompletedEvent(
                UUID.randomUUID(), UUID.randomUUID(), "NETCO", LocalDate.of(2026, 12, 16),
                "BALANCED", 5, 0, 1, Instant.now()
        );

        bridge.onPaymentOutcome(paymentEvent);
        bridge.onReconciliationRequested(reqEvent);
        bridge.onReconciliationCompleted(doneEvent);

        verify(template).convertAndSend(RabbitMessagingConfig.EVENTS_EXCHANGE, RabbitMessagingConfig.ROUTING_PAYMENT_OUTCOME, paymentEvent);
        verify(template).convertAndSend(RabbitMessagingConfig.EVENTS_EXCHANGE, RabbitMessagingConfig.ROUTING_RECON_REQUESTED, reqEvent);
        verify(template).convertAndSend(RabbitMessagingConfig.EVENTS_EXCHANGE, RabbitMessagingConfig.ROUTING_RECON_COMPLETED, doneEvent);
    }

    @Test
    void bridgeSwallowsBrokerExceptionsSoPaymentsNeverFail() {
        AmqpTemplate template = mock(AmqpTemplate.class);
        doThrow(new RuntimeException("Broker down"))
                .when(template).convertAndSend(any(String.class), any(String.class), any(Object.class));
        RabbitEventBridge bridge = new RabbitEventBridge(template);

        bridge.onPaymentOutcome(new PaymentOutcomeEvent(
                UUID.randomUUID(), "PAY-RABBIT-2", UUID.randomUUID(),
                PaymentStatus.COMPLETED, Money.ofEgp("100.00"), "Confirmed", Instant.now()
        ));
    }

    @Test
    void consumersDelegateToNotificationAndReconciliationServices() {
        StubNotificationService notificationService = new StubNotificationService();
        StubReconciliationService reconciliationService = new StubReconciliationService();

        RabbitNotificationConsumer notifConsumer = new RabbitNotificationConsumer(notificationService);
        RabbitReconciliationConsumer reconConsumer = new RabbitReconciliationConsumer(reconciliationService);

        PaymentOutcomeEvent paymentEvent = new PaymentOutcomeEvent(
                UUID.randomUUID(), "PAY-RABBIT-3", UUID.randomUUID(),
                PaymentStatus.FAILED, Money.ofEgp("100.00"), "Biller refused", Instant.now()
        );
        notifConsumer.onPaymentOutcome(paymentEvent);
        assertThat(notificationService.lastEvent).isEqualTo(paymentEvent);

        ReconciliationRequestedEvent reqEvent = new ReconciliationRequestedEvent(
                null, "ELECTROCO", "ELECTROCO_2026-12-16.json", LocalDate.of(2026, 12, 16),
                true, "[]", null, Instant.now()
        );
        reconConsumer.onReconciliationRequested(reqEvent);
        assertThat(reconciliationService.lastCommand).isNotNull();
        assertThat(reconciliationService.lastCommand.billerCode()).isEqualTo("ELECTROCO");
        assertThat(reconciliationService.lastCommand.fileName()).isEqualTo("ELECTROCO_2026-12-16.json");

        reconConsumer.onReconciliationCompleted(new ReconciliationCompletedEvent(
                UUID.randomUUID(), UUID.randomUUID(), "ELECTROCO", LocalDate.of(2026, 12, 16),
                "DISCREPANCY_FOUND", 10, 1, 0, Instant.now()
        ));
    }

    private static final class StubNotificationService extends NotificationService {
        private PaymentOutcomeEvent lastEvent;

        private StubNotificationService() {
            super(null, null, null, List.of());
        }

        @Override
        public int handlePaymentOutcome(PaymentOutcomeEvent event) {
            this.lastEvent = event;
            return 2;
        }
    }

    private static final class StubReconciliationService extends ReconciliationService {
        private ReconcileSettlementCommand lastCommand;

        private StubReconciliationService() {
            super(null, null, null, null, null, null, null);
        }

        @Override
        public ReconciliationReportDetails reconcile(ReconcileSettlementCommand command) {
            this.lastCommand = command;
            return null;
        }
    }
}