package com.paylink.notification.infrastructure.listener;

import com.paylink.notification.application.LifecycleNotificationService;
import com.paylink.notification.application.NotificationAsyncConfig;
import com.paylink.shared.domain.event.DomainEvent.AccountBlockStatusChangedEvent;
import com.paylink.shared.domain.event.DomainEvent.AccountUpgradedEvent;
import com.paylink.shared.domain.event.DomainEvent.RefundOutcomeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class LifecycleNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(LifecycleNotificationListener.class);

    private final LifecycleNotificationService lifecycleNotificationService;

    public LifecycleNotificationListener(LifecycleNotificationService lifecycleNotificationService) {
        this.lifecycleNotificationService = lifecycleNotificationService;
    }

    @Async(NotificationAsyncConfig.EXECUTOR_NAME)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onRefundOutcome(RefundOutcomeEvent event) {
        try {
            lifecycleNotificationService.handleRefundOutcome(event);
        } catch (RuntimeException ex) {
            log.error("Could not process refund notification for {}", event.refundId(), ex);
        }
    }

    @Async(NotificationAsyncConfig.EXECUTOR_NAME)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onAccountUpgraded(AccountUpgradedEvent event) {
        try {
            lifecycleNotificationService.handleAccountUpgraded(event);
        } catch (RuntimeException ex) {
            log.error("Could not process upgrade notification for {}", event.customerId(), ex);
        }
    }

    @Async(NotificationAsyncConfig.EXECUTOR_NAME)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onAccountBlockStatusChanged(AccountBlockStatusChangedEvent event) {
        try {
            lifecycleNotificationService.handleAccountBlockStatusChanged(event);
        } catch (RuntimeException ex) {
            log.error("Could not process account block notification for {}", event.userId(), ex);
        }
    }
}