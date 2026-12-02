package com.paylink.payment.domain.state;

import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.domain.model.PaymentTransitionRecord;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;

import java.time.Instant;

public final class InitiatedState implements PaymentState {

    @Override
    public PaymentStatus status() {
        return PaymentStatus.INITIATED;
    }

    @Override
    public PaymentTransitionRecord transitionTo(Payment payment, PaymentStatus targetState, String reason, Instant at) {
        return switch (targetState) {
            case FUNDS_HELD -> payment.applyTransition(PaymentStatus.FUNDS_HELD, reason, at);
            case REJECTED -> {
                payment.recordFailureReason(reason);
                yield payment.applyTransition(PaymentStatus.REJECTED, reason, at);
            }
            default -> throw illegalTransition(targetState);
        };
    }
}