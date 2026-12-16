package com.paylink.reconciliation.infrastructure.listener;

import com.paylink.reconciliation.application.ReconciliationService;
import com.paylink.reconciliation.application.ReconciliationService.ReconcileSettlementCommand;
import com.paylink.shared.domain.event.DomainEvent.ReconciliationCompletedEvent;
import com.paylink.shared.domain.event.DomainEvent.ReconciliationRequestedEvent;
import com.paylink.shared.infrastructure.messaging.RabbitMessagingConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * RabbitMQ consumer for Reconciliation module (Phase 2 event-driven evolution).
 */
@Component
@ConditionalOnProperty(name = "paylink.messaging.broker-enabled", havingValue = "true")
public class RabbitReconciliationConsumer {

    private static final Logger log = LoggerFactory.getLogger(RabbitReconciliationConsumer.class);

    private final ReconciliationService reconciliationService;

    public RabbitReconciliationConsumer(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @RabbitListener(queues = RabbitMessagingConfig.RECONCILIATION_REQUESTS_QUEUE)
    public void onReconciliationRequested(ReconciliationRequestedEvent event) {
        try {
            reconciliationService.reconcile(new ReconcileSettlementCommand(
                    event.billerId(),
                    event.billerCode(),
                    event.fileName(),
                    event.settlementDate(),
                    event.complete(),
                    event.content(),
                    event.adminUserId()
            ));
        } catch (RuntimeException ex) {
            log.error("Async reconciliation failed for file {}", event.fileName(), ex);
        }
    }

    @RabbitListener(queues = RabbitMessagingConfig.RECONCILIATION_EVENTS_QUEUE)
    public void onReconciliationCompleted(ReconciliationCompletedEvent event) {
        if (event.mismatchedCount() > 0) {
            log.warn("Reconciliation alert: report {} for {} ({}) found {} discrepancies (status={})",
                    event.reportId(), event.billerCode(), event.settlementDate(),
                    event.mismatchedCount(), event.reportStatus());
        } else {
            log.info("Reconciliation completed cleanly: report {} for {} ({}) matched {} records, resolved {} unknowns",
                    event.reportId(), event.billerCode(), event.settlementDate(),
                    event.matchedCount(), event.resolvedUnknownCount());
        }
    }
}