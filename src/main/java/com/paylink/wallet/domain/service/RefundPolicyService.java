package com.paylink.wallet.domain.service;

import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.PaymentLookupPort.PaymentSummary;
import com.paylink.wallet.domain.model.RefundRequest;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class RefundPolicyService {

    public RefundRequest createRefundRequest(
            PaymentSummary payment,
            UUID requestedByUserId,
            boolean hasExistingRefundRequest,
            String reason,
            Instant createdAt
    ) {
        Objects.requireNonNull(payment, "payment cannot be null");
        Objects.requireNonNull(requestedByUserId, "requestedByUserId cannot be null");
        Objects.requireNonNull(createdAt, "createdAt cannot be null");

        validateEligibility(payment, requestedByUserId, hasExistingRefundRequest);

        return RefundRequest.createPending(
                payment.paymentId(),
                payment.paymentReference(),
                requestedByUserId,
                payment.agentId(),
                payment.principalAmount(),
                resolveReversibleCommission(payment),
                reason,
                createdAt
        );
    }

    private void validateEligibility(
            PaymentSummary payment,
            UUID requestedByUserId,
            boolean hasExistingRefundRequest
    ) {
        if (payment.status() != PaymentStatus.COMPLETED) {
            throw new IllegalStateException(
                    "Refunds are only allowed for COMPLETED payments; current status: " + payment.status()
            );
        }
        if (payment.customerId() == null || !payment.customerId().equals(requestedByUserId)) {
            throw new IllegalArgumentException("Customer is not authorized to request a refund for this payment");
        }
        if (hasExistingRefundRequest) {
            throw new IllegalStateException("A refund request already exists for payment: " + payment.paymentReference());
        }
    }

    private Money resolveReversibleCommission(PaymentSummary payment) {
        if (payment.agentId() != null
                && payment.commissionAmount() != null
                && payment.commissionAmount().isPositive()) {
            return payment.commissionAmount();
        }
        return Money.zero();
    }
}