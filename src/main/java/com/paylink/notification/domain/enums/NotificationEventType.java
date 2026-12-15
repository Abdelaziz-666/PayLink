package com.paylink.notification.domain.enums;

/** Which payment outcome a template is for. Values match notification_templates.event_type in V5. */
public enum NotificationEventType {
    PAYMENT_COMPLETED,
    PAYMENT_FAILED
}
