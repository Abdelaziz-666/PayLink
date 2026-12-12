package com.paylink.notification.infrastructure.scheduler;

import com.paylink.notification.application.NotificationService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Wakes up regularly and sends the notifications whose retry time has come:
 * retries 1 to 3, and the recovery queue. It is deliberately NOT transactional, so one failing
 * notification cannot roll back or block the others (US #23 Scenario 7).
 */
@Component
public class NotificationRetryScheduler {

    private static final int BATCH_SIZE = 50;

    private final NotificationService notificationService;

    public NotificationRetryScheduler(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelayString = "${paylink.notifications.retry-poll-ms:30000}")
    public int processDueNotifications() {
        return notificationService.processDueNotifications(BATCH_SIZE);
    }
}
