package com.paylink.notification.infrastructure.persistence;

import com.paylink.notification.domain.enums.NotificationEventType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationTemplateJpaRepository extends JpaRepository<NotificationTemplateEntity, UUID> {

    List<NotificationTemplateEntity> findByEventTypeAndActiveTrue(NotificationEventType eventType);
}
