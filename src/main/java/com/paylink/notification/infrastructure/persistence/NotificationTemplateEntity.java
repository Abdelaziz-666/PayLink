package com.paylink.notification.infrastructure.persistence;

import com.paylink.notification.domain.enums.NotificationChannel;
import com.paylink.notification.domain.enums.NotificationEventType;
import com.paylink.notification.domain.model.NotificationTemplate;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/** Maps the notification_templates table (V5). */
@Entity
@Table(name = "notification_templates")
public class NotificationTemplateEntity {

    @Id
    @Column(name = "template_id", nullable = false, updatable = false)
    private UUID templateId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 20)
    private NotificationChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 40)
    private NotificationEventType eventType;

    @Column(name = "message_template", nullable = false, columnDefinition = "TEXT")
    private String messageTemplate;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected NotificationTemplateEntity() {
    }

    public NotificationTemplateEntity(
            UUID templateId,
            NotificationChannel channel,
            NotificationEventType eventType,
            String messageTemplate,
            boolean active
    ) {
        this.templateId = templateId;
        this.channel = channel;
        this.eventType = eventType;
        this.messageTemplate = messageTemplate;
        this.active = active;
    }

    public NotificationTemplate toDomain() {
        return new NotificationTemplate(templateId, channel, eventType, messageTemplate, active);
    }
}
