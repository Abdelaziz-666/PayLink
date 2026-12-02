package com.paylink.unit.wallet;

import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.PaymentLookupPort.PaymentSummary;
import com.paylink.wallet.domain.enums.RefundStatus;
import com.paylink.wallet.domain.model.RefundRequest;
import com.paylink.wallet.domain.service.RefundPolicyService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RefundDomainTest {

    private final RefundPolicyService refundPolicy = new RefundPolicyService();

    @Test
    void shouldCreatePendingRefundForPrincipalOnlyWhenPaymentCompleted() {
        UUID customerId = UUID.randomUUID();
        UUID agentId = UUID.randomUUID();
        PaymentSummary payment = new PaymentSummary(
                UUID.randomUUID(),
                "PAY-2026-100",
                customerId,
                agentId,
                PaymentStatus.COMPLETED,
                Money.ofEgp("150.00"),
                Money.ofEgp("1.00")
        );

        RefundRequest request = refundPolicy.createRefundRequest(
                payment,
                customerId,
                false,
                "Wrong meter number entered",
                Instant.now()
        );

        assertEquals(RefundStatus.PENDING, request.getStatus());
        assertEquals("PAY-2026-100", request.getPaymentReference());
        assertEquals(agentId, request.getAgentId());
        assertEquals(Money.ofEgp("150.00"), request.getRefundAmount());
        assertEquals(Money.ofEgp("1.00"), request.getReversedCommission());
        assertTrue(request.hasCommissionToReverse());
    }

    @Test
    void shouldRejectRefundCreationForNonCompletedOrUnauthorizedOrDuplicateOrBlankReasonRequest() {
        UUID customerId = UUID.randomUUID();
        PaymentSummary failedPayment = new PaymentSummary(
                UUID.randomUUID(), "PAY-2026-101", customerId, null,
                PaymentStatus.FAILED, Money.ofEgp("100.00"), Money.zero()
        );

        assertThrows(IllegalStateException.class, () ->
                refundPolicy.createRefundRequest(failedPayment, customerId, false, "Reason", Instant.now())
        );

        PaymentSummary completedPayment = new PaymentSummary(
                UUID.randomUUID(), "PAY-2026-102", customerId, null,
                PaymentStatus.COMPLETED, Money.ofEgp("100.00"), Money.zero()
        );

        assertThrows(IllegalArgumentException.class, () ->
                refundPolicy.createRefundRequest(completedPayment, UUID.randomUUID(), false, "Reason", Instant.now())
        );

        assertThrows(IllegalStateException.class, () ->
                refundPolicy.createRefundRequest(completedPayment, customerId, true, "Reason", Instant.now())
        );

        assertThrows(IllegalArgumentException.class, () ->
                refundPolicy.createRefundRequest(completedPayment, customerId, false, "   ", Instant.now())
        );
    }

    @Test
    void shouldApproveAndRejectPendingRefundRequestOnlyOnce() {
        UUID customerId = UUID.randomUUID();
        UUID supportId = UUID.randomUUID();
        PaymentSummary payment = new PaymentSummary(
                UUID.randomUUID(), "PAY-2026-103", customerId, null,
                PaymentStatus.COMPLETED, Money.ofEgp("80.00"), Money.zero()
        );

        RefundRequest request = refundPolicy.createRefundRequest(
                payment, customerId, false, "Duplicate bill payment", Instant.now()
        );

        request.approve(supportId, "Verified with biller", Instant.now());
        assertEquals(RefundStatus.APPROVED, request.getStatus());
        assertEquals(supportId, request.getReviewedBySupportId());
        assertNotNull(request.getReviewedAt());

        assertThrows(IllegalStateException.class, () ->
                request.reject(supportId, "Late rejection", Instant.now())
        );
    }

    @Test
    void shouldRejectDirectCustomerRefundWithoutCommissionReversal() {
        UUID customerId = UUID.randomUUID();
        UUID supportId = UUID.randomUUID();
        PaymentSummary directPayment = new PaymentSummary(
                UUID.randomUUID(), "PAY-2026-104", customerId, null,
                PaymentStatus.COMPLETED, Money.ofEgp("120.00"), Money.zero()
        );

        RefundRequest request = refundPolicy.createRefundRequest(
                directPayment, customerId, false, "Service already paid", Instant.now()
        );

        assertNull(request.getAgentId());
        assertFalse(request.hasCommissionToReverse());
        assertEquals(Money.zero(), request.getReversedCommission());

        request.reject(supportId, "Confirmed valid utility receipt", Instant.now());
        assertEquals(RefundStatus.REJECTED, request.getStatus());
        assertEquals("Confirmed valid utility receipt", request.getReviewNote());

        assertThrows(IllegalStateException.class, () ->
                request.approve(supportId, "Cannot re-approve", Instant.now())
        );
    }
}