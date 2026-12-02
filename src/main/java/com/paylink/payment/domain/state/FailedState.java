package com.paylink.payment.domain.state;

import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.domain.model.PaymentTransitionRecord;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;

import java.time.Instant;

public final class FailedState implements PaymentState {

    @Override
    public PaymentStatus status() {
        return PaymentStatus.FAILED;
    }

    @Override
    public PaymentTransitionRecord transitionTo(Payment payment, PaymentStatus targetState, String reason, Instant at) {
        if (targetState != PaymentStatus.REFUNDED) {
            throw illegalTransition(targetState);
        }
        return payment.applyTransition(PaymentStatus.REFUNDED, reason, at);
    }
}