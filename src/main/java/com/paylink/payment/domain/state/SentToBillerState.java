package com.paylink.payment.domain.state;

import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.domain.model.PaymentTransitionRecord;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;

import java.time.Duration;
import java.time.Instant;

public final class SentToBillerState implements PaymentState {

    @Override
    public PaymentStatus status() {
        return PaymentStatus.SENT_TO_BILLER;
    }

    @Override
    public PaymentTransitionRecord transitionTo(Payment payment, PaymentStatus targetState, String reason, Instant at) {
        return switch (targetState) {
            case COMPLETED -> payment.applyTransition(PaymentStatus.COMPLETED, reason, at);
            case FAILED -> {
                payment.recordFailureReason(reason);
                yield payment.applyTransition(PaymentStatus.FAILED, reason, at);
            }
            case UNKNOWN -> {
                payment.updateNextRetryAt(at.plus(Duration.ofMinutes(1)));
                yield payment.applyTransition(PaymentStatus.UNKNOWN, reason, at);
            }
            default -> throw illegalTransition(targetState);
        };
    }
}