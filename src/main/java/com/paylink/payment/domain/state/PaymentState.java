package com.paylink.payment.domain.state;

import com.paylink.payment.domain.exception.InvalidPaymentTransitionException;
import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.domain.model.PaymentTransitionRecord;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;

import java.time.Instant;

public interface PaymentState {

    PaymentStatus status();

    PaymentTransitionRecord transitionTo(Payment payment, PaymentStatus targetState, String reason, Instant at);

    default boolean canRetry(Payment payment) {
        return false;
    }

    default void recordRequeryAttempt(Payment payment, Instant at) {
        throw new IllegalStateException("Payment cannot be re-queried in state " + status());
    }

    default boolean isTerminal() {
        return false;
    }

    default InvalidPaymentTransitionException illegalTransition(PaymentStatus targetState) {
        return new InvalidPaymentTransitionException(status(), targetState);
    }
}