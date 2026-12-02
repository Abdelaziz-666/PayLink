package com.paylink.unit.payment;

import com.paylink.payment.domain.exception.InvalidPaymentTransitionException;
import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.domain.model.PaymentTransitionRecord;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentLifecycleDomainTest {

    private static final Instant BASE_TIME = Instant.parse("2026-12-02T10:00:00Z");

    private Payment newSamplePayment() {
        return Payment.initiate(
                "PAY-2026-0001",
                "idem-key-001",
                "hash-abc",
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                null,
                PaymentChannel.APP,
                false,
                "123456789",
                Map.of("meterNumber", "123456789"),
                Money.ofEgp("350.00"),
                Money.ofEgp("2.50"),
                Money.zero(),
                BASE_TIME
        );
    }

    @Test
    void shouldStartInInitiatedStateWithInitialHistoryRecord() {
        Payment payment = newSamplePayment();

        assertEquals(PaymentStatus.INITIATED, payment.getState());
        assertEquals(Money.ofEgp("352.50"), payment.getTotalAmount());
        assertEquals(1, payment.getHistory().size());

        PaymentTransitionRecord initial = payment.getHistory().get(0);
        assertNull(initial.previousState());
        assertEquals(PaymentStatus.INITIATED, initial.newState());
    }

    @Test
    void shouldFollowHappyPathFromInitiatedToCompleted() {
        Payment payment = newSamplePayment();

        payment.transitionTo(PaymentStatus.FUNDS_HELD, "Funds reserved", BASE_TIME.plusSeconds(1));
        payment.transitionTo(PaymentStatus.SENT_TO_BILLER, "Dispatched to ElectroCo", BASE_TIME.plusSeconds(2));
        payment.transitionTo(PaymentStatus.COMPLETED, "Confirmed by ElectroCo", BASE_TIME.plusSeconds(3));

        assertEquals(PaymentStatus.COMPLETED, payment.getState());
        assertTrue(payment.isTerminal());
        assertEquals(4, payment.getHistory().size());
    }

    @Test
    void shouldAllowRejectionFromInitiatedWhenFraudOrBalanceFails() {
        Payment payment = newSamplePayment();

        payment.transitionTo(PaymentStatus.REJECTED, "Insufficient available balance", BASE_TIME.plusSeconds(1));

        assertEquals(PaymentStatus.REJECTED, payment.getState());
        assertTrue(payment.isTerminal());
        assertThrows(
                InvalidPaymentTransitionException.class,
                () -> payment.transitionTo(PaymentStatus.FUNDS_HELD, "Retry hold", BASE_TIME.plusSeconds(2))
        );
    }

    @Test
    void shouldTransitionFromSentToBillerToFailedAndThenRefunded() {
        Payment payment = newSamplePayment();
        payment.transitionTo(PaymentStatus.FUNDS_HELD, "Funds reserved", BASE_TIME.plusSeconds(1));
        payment.transitionTo(PaymentStatus.SENT_TO_BILLER, "Dispatched to AquaCo", BASE_TIME.plusSeconds(2));

        payment.transitionTo(PaymentStatus.FAILED, "AquaCo rejected bill", BASE_TIME.plusSeconds(4));
        assertEquals(PaymentStatus.FAILED, payment.getState());

        payment.transitionTo(PaymentStatus.REFUNDED, "Hold released to wallet", BASE_TIME.plusSeconds(5));
        assertEquals(PaymentStatus.REFUNDED, payment.getState());
        assertTrue(payment.isTerminal());
    }

    @Test
    void shouldPreventDirectRefundFromUnknownWithoutConfirmingFailureFirst() {
        Payment payment = newSamplePayment();
        payment.transitionTo(PaymentStatus.FUNDS_HELD, "Funds reserved", BASE_TIME.plusSeconds(1));
        payment.transitionTo(PaymentStatus.SENT_TO_BILLER, "Dispatched", BASE_TIME.plusSeconds(2));
        payment.transitionTo(PaymentStatus.UNKNOWN, "Biller timeout after 10s", BASE_TIME.plusSeconds(12));

        assertThrows(
                InvalidPaymentTransitionException.class,
                () -> payment.transitionTo(PaymentStatus.REFUNDED, "Premature refund", BASE_TIME.plusSeconds(15))
        );
        assertEquals(PaymentStatus.UNKNOWN, payment.getState());
    }

    @Test
    void shouldScheduleUnknownRequeriesAtOneFiveAndFifteenMinutes() {
        Payment payment = newSamplePayment();
        payment.transitionTo(PaymentStatus.FUNDS_HELD, "Funds reserved", BASE_TIME.plusSeconds(1));
        payment.transitionTo(PaymentStatus.SENT_TO_BILLER, "Dispatched", BASE_TIME.plusSeconds(2));

        Instant timeoutAt = BASE_TIME.plusSeconds(12);
        payment.transitionTo(PaymentStatus.UNKNOWN, "Timeout", timeoutAt);

        assertTrue(payment.canRetry());
        assertEquals(0, payment.getRetryCount());
        assertEquals(timeoutAt.plus(Duration.ofMinutes(1)), payment.getNextRetryAt());

        Instant retry1At = timeoutAt.plus(Duration.ofMinutes(1));
        payment.recordUnknownRequeryAttempt(retry1At);
        assertEquals(1, payment.getRetryCount());
        assertTrue(payment.canRetry());
        assertEquals(retry1At.plus(Duration.ofMinutes(5)), payment.getNextRetryAt());

        Instant retry2At = retry1At.plus(Duration.ofMinutes(5));
        payment.recordUnknownRequeryAttempt(retry2At);
        assertEquals(2, payment.getRetryCount());
        assertTrue(payment.canRetry());
        assertEquals(retry2At.plus(Duration.ofMinutes(15)), payment.getNextRetryAt());

        Instant retry3At = retry2At.plus(Duration.ofMinutes(15));
        payment.recordUnknownRequeryAttempt(retry3At);
        assertEquals(3, payment.getRetryCount());
        assertFalse(payment.canRetry());
        assertNull(payment.getNextRetryAt());
    }

    @Test
    void shouldResolveUnknownToCompletedOrFailedAndForbidFurtherTransitions() {
        Payment completedFromUnknown = newSamplePayment();
        completedFromUnknown.transitionTo(PaymentStatus.FUNDS_HELD, "Held", BASE_TIME.plusSeconds(1));
        completedFromUnknown.transitionTo(PaymentStatus.SENT_TO_BILLER, "Sent", BASE_TIME.plusSeconds(2));
        completedFromUnknown.transitionTo(PaymentStatus.UNKNOWN, "Timeout", BASE_TIME.plusSeconds(12));
        completedFromUnknown.transitionTo(PaymentStatus.COMPLETED, "Late callback success", BASE_TIME.plusSeconds(60));

        assertEquals(PaymentStatus.COMPLETED, completedFromUnknown.getState());
        assertNull(completedFromUnknown.getNextRetryAt());
        assertThrows(
                InvalidPaymentTransitionException.class,
                () -> completedFromUnknown.transitionTo(PaymentStatus.FAILED, "Late fail", BASE_TIME.plusSeconds(90))
        );

        Payment failedFromUnknown = newSamplePayment();
        failedFromUnknown.transitionTo(PaymentStatus.FUNDS_HELD, "Held", BASE_TIME.plusSeconds(1));
        failedFromUnknown.transitionTo(PaymentStatus.SENT_TO_BILLER, "Sent", BASE_TIME.plusSeconds(2));
        failedFromUnknown.transitionTo(PaymentStatus.UNKNOWN, "Timeout", BASE_TIME.plusSeconds(12));
        failedFromUnknown.transitionTo(PaymentStatus.FAILED, "Reconciliation missing", BASE_TIME.plusSeconds(60));
        failedFromUnknown.transitionTo(PaymentStatus.REFUNDED, "Hold released", BASE_TIME.plusSeconds(61));

        List<PaymentStatus> recordedStates = failedFromUnknown.getHistory().stream()
                .map(PaymentTransitionRecord::newState)
                .toList();
        assertEquals(
                List.of(
                        PaymentStatus.INITIATED,
                        PaymentStatus.FUNDS_HELD,
                        PaymentStatus.SENT_TO_BILLER,
                        PaymentStatus.UNKNOWN,
                        PaymentStatus.FAILED,
                        PaymentStatus.REFUNDED
                ),
                recordedStates
        );
        assertNotNull(failedFromUnknown.getUpdatedAt());
    }
}