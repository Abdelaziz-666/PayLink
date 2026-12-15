package com.paylink.shared.ports;

import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Port used by the reconciliation module to query biller payments and resolve
 * UNKNOWN payments without crossing module persistence boundaries.
 */
public interface PaymentReconciliationPort {

    List<PaymentSnapshot> findPaymentsForReconciliation(
            UUID billerId,
            Instant windowStartInclusive,
            Instant windowEndExclusive,
            Collection<String> externalReferences
    );

    boolean resolveUnknownToCompleted(
            UUID paymentId,
            String billerTxRef,
            String reason,
            Instant resolvedAt
    );

    boolean resolveUnknownToFailedAndReleaseHold(
            UUID paymentId,
            String reason,
            Instant resolvedAt
    );

    record PaymentSnapshot(
            UUID paymentId,
            String paymentReference,
            String billerTxRef,
            UUID customerId,
            UUID agentId,
            PaymentStatus status,
            Money principalAmount,
            Money feeAmount,
            Money commissionAmount,
            Money totalAmount,
            Instant occurredAt
    ) {}
}
