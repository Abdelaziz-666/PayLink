package com.paylink.notification.domain.enums;

/** Which lifecycle event a notification template is for. Values match notification_templates.event_type. */
public enum NotificationEventType {
    PAYMENT_COMPLETED,
    PAYMENT_FAILED,
    REFUND_APPROVED,
    REFUND_REJECTED,
    ACCOUNT_UPGRADED,
    ACCOUNT_BLOCKED,
    ACCOUNT_UNBLOCKED
}