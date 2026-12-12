package com.paylink.notification.domain.model;

import com.paylink.notification.domain.enums.NotificationChannel;
import com.paylink.notification.domain.enums.NotificationEventType;

import java.util.Map;
import java.util.UUID;

/** A message template such as "Your payment of {{amount}} EGP ... (Ref: {{reference}})". */
public record NotificationTemplate(
        UUID templateId,
        NotificationChannel channel,
        NotificationEventType eventType,
        String messageTemplate,
        boolean active
) {

    /** Replaces every {{key}} with its value. A key with no value is replaced by an empty text. */
    public String render(Map<String, String> values) {
        String result = messageTemplate;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String value = entry.getValue() == null ? "" : entry.getValue();
            result = result.replace("{{" + entry.getKey() + "}}", value);
        }
        return result;
    }
}
