package com.paylink.notification.infrastructure.persistence;

import com.paylink.notification.domain.enums.NotificationStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface NotificationJpaRepository extends JpaRepository<NotificationEntity, UUID> {

    /** Used to ignore duplicate events: one notification per payment and template (US #22 Scenario 8). */
    boolean existsByPaymentIdAndTemplateId(UUID paymentId, UUID templateId);

    List<NotificationEntity> findByPaymentIdOrderByCreatedAtAsc(UUID paymentId);

    List<NotificationEntity> findTop50ByUserIdOrderByCreatedAtDesc(UUID userId);

    List<NotificationEntity> findTop50ByOrderByCreatedAtDesc();

    /** Notifications whose retry time has come: retrying ones, plus undelivered ones in the recovery queue. */
    @Query("""
            SELECT n.notificationId FROM NotificationEntity n
            WHERE n.nextRetryAt <= :now
              AND (n.deliveryStatus IN :retryable
                   OR (n.deliveryStatus = :undelivered AND n.inRecoveryQueue = true))
            ORDER BY n.nextRetryAt
            """)
    List<UUID> findDueIds(
            @Param("now") Instant now,
            @Param("retryable") Collection<NotificationStatus> retryable,
            @Param("undelivered") NotificationStatus undelivered,
            Pageable pageable
    );
}