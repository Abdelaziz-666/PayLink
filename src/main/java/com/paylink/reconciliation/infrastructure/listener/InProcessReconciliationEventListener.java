package com.paylink.reconciliation.infrastructure.listener;

import com.paylink.notification.application.NotificationAsyncConfig;
import com.paylink.reconciliation.application.ReconciliationService;
import com.paylink.reconciliation.application.ReconciliationService.ReconcileSettlementCommand;
import com.paylink.shared.domain.event.DomainEvent.ReconciliationCompletedEvent;
import com.paylink.shared.domain.event.DomainEvent.ReconciliationRequestedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * In-process async listener for Reconciliation when RabbitMQ broker mode is disabled.
 */
@Component
@ConditionalOnProperty(name = "paylink.messaging.broker-enabled", havingValue = "false", matchIfMissing = true)
public class InProcessReconciliationEventListener {

    private static final Logger log = LoggerFactory.getLogger(InProcessReconciliationEventListener.class);

    private final ReconciliationService reconciliationService;

    public InProcessReconciliationEventListener(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @Async(NotificationAsyncConfig.EXECUTOR_NAME)
    @EventListener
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
            log.error("In-process async reconciliation failed for file {}", event.fileName(), ex);
        }
    }

    @EventListener
    public void onReconciliationCompleted(ReconciliationCompletedEvent event) {
        log.info("Reconciliation completed event: reportId={}, biller={}, status={}, mismatches={}",
                event.reportId(), event.billerCode(), event.reportStatus(), event.mismatchedCount());
    }
}