package com.paylink.shared.domain.event;

import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public interface DomainEvent {
    Instant occurredAt();

    record PaymentOutcomeEvent(
            UUID paymentId,
            String paymentReference,
            UUID customerId,
            PaymentStatus outcome, // COMPLETED or FAILED
            Money totalAmount,
            String reason,
            Instant occurredAt
    ) implements DomainEvent {}

    record ExternalPaymentResolutionEvent(
            UUID paymentId,
            String paymentReference,
            PaymentStatus resolvedStatus, // COMPLETED or FAILED
            String billerTxRef,
            String reason,
            Instant occurredAt
    ) implements DomainEvent {}

    record ReconciliationRequestedEvent(
            UUID billerId,
            String billerCode,
            String fileName,
            LocalDate settlementDate,
            boolean complete,
            String content,
            UUID adminUserId,
            Instant occurredAt
    ) implements DomainEvent {}

    record ReconciliationCompletedEvent(
            UUID reportId,
            UUID billerId,
            String billerCode,
            LocalDate settlementDate,
            String reportStatus,
            int matchedCount,
            int mismatchedCount,
            int resolvedUnknownCount,
            Instant occurredAt
    ) implements DomainEvent {}

    record RefundOutcomeEvent(
            UUID refundId,
            UUID paymentId,
            String paymentReference,
            UUID customerId,
            boolean approved,
            Money refundAmount,
            String reason,
            Instant occurredAt
    ) implements DomainEvent {}

    record AccountUpgradedEvent(
            UUID customerId,
            String newTier,
            Money newDailyLimit,
            String reason,
            Instant occurredAt
    ) implements DomainEvent {}

    record AccountBlockStatusChangedEvent(
            UUID userId,
            boolean blocked,
            String triggerType,
            String reason,
            Instant occurredAt
    ) implements DomainEvent {}
}