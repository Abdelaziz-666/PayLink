package com.paylink.notification.domain.enums;

/**
 * Delivery status of ONE notification. It is separate from the payment status (US #23 Scenario 8).
 * PENDING: created, not sent yet. SENT: delivered. FAILED: an attempt failed and a retry is scheduled.
 * UNDELIVERED: the initial attempt and all 3 retries failed (it may still be in the recovery queue).
 */
public enum NotificationStatus {
    PENDING,
    SENT,
    FAILED,
    UNDELIVERED
}
