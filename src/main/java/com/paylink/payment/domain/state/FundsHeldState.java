package com.paylink.payment.domain.state;

import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.domain.model.PaymentTransitionRecord;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;

import java.time.Instant;

public final class FundsHeldState implements PaymentState {

    @Override
    public PaymentStatus status() {
        return PaymentStatus.FUNDS_HELD;
    }

    @Override
    public PaymentTransitionRecord transitionTo(Payment payment, PaymentStatus targetState, String reason, Instant at) {
        if (targetState != PaymentStatus.SENT_TO_BILLER) {
            throw illegalTransition(targetState);
        }
        return payment.applyTransition(PaymentStatus.SENT_TO_BILLER, reason, at);
    }
}