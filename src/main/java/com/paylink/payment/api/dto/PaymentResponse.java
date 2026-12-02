package com.paylink.payment.api.dto;

import com.paylink.payment.domain.model.Payment;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(
        UUID paymentId,
        String paymentReference,
        UUID customerId,
        UUID agentId,
        UUID billerId,
        UUID serviceId,
        PaymentChannel channel,
        String billerAccountRef,
        BigDecimal principalAmountEgp,
        BigDecimal feeAmountEgp,
        BigDecimal commissionAmountEgp,
        BigDecimal totalAmountEgp,
        PaymentStatus state,
        String billerTxRef,
        String failureReason,
        int retryCount,
        Instant nextRetryAt,
        Instant occurredAt,
        Instant updatedAt,
        boolean idempotentReplay
) {

    public static PaymentResponse from(Payment payment, boolean replayed) {
        return new PaymentResponse(
                payment.getPaymentId(),
                payment.getPaymentReference(),
                payment.getCustomerId(),
                payment.getAgentId(),
                payment.getBillerId(),
                payment.getServiceId(),
                payment.getChannel(),
                payment.getBillerAccountRef(),
                payment.getPrincipalAmount().amount(),
                payment.getFeeAmount().amount(),
                payment.getCommissionAmount().amount(),
                payment.getTotalAmount().amount(),
                payment.getState(),
                payment.getBillerTxRef(),
                payment.getFailureReason(),
                payment.getRetryCount(),
                payment.getNextRetryAt(),
                payment.getOccurredAt(),
                payment.getUpdatedAt(),
                replayed
        );
    }
}