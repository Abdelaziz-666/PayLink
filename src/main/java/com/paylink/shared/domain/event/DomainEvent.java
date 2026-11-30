package com.paylink.shared.domain.event;

import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import java.time.Instant;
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
}