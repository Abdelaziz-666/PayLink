package com.paylink.notification.infrastructure.listener;

import com.paylink.notification.application.NotificationAsyncConfig;
import com.paylink.notification.application.NotificationService;
import com.paylink.shared.domain.event.DomainEvent.PaymentOutcomeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Observer pattern: the payment module announces "this payment completed/failed" and knows nothing
 * about SMS or push. This class listens and reacts.
 *
 * AFTER_COMMIT: it runs only if the payment really committed. @Async: it runs on its own thread, so
 * the payment response is never delayed. The try/catch makes sure nothing can escape and affect the payment.
 */
@Component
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
