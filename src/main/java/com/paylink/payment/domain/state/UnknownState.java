package com.paylink.payment.domain.state;

import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.domain.model.PaymentTransitionRecord;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;

import java.time.Duration;
import java.time.Instant;

public final class UnknownState implements PaymentState {

    @Override
    public PaymentStatus status() {
        return PaymentStatus.UNKNOWN;
    }

    @Override
    public PaymentTransitionRecord transitionTo(Payment payment, PaymentStatus targetState, String reason, Instant at) {
        return switch (targetState) {
            case COMPLETED -> {
                payment.updateNextRetryAt(null);
                yield payment.applyTransition(PaymentStatus.COMPLETED, reason, at);
            }
            case FAILED -> {
                payment.updateNextRetryAt(null);
                payment.recordFailureReason(reason);
                yield payment.applyTransition(PaymentStatus.FAILED, reason, at);
            }
            default -> throw illegalTransition(targetState);
        };
    }

    @Override
    public boolean canRetry(Payment payment) {
        return payment.getRetryCount() < Payment.MAX_UNKNOWN_RETRIES;
    }

    @Override
    public void recordRequeryAttempt(Payment payment, Instant at) {
        if (!canRetry(payment)) {
            throw new IllegalStateException("Maximum unknown requery attempts reached for payment " + payment.getPaymentReference());
        }
        int attempt = payment.incrementRetryCount(at);
        Instant nextRetry = switch (attempt) {
            case 1 -> at.plus(Duration.ofMinutes(5));
            case 2 -> at.plus(Duration.ofMinutes(15));
            default -> null;
        };
        payment.updateNextRetryAt(nextRetry);
    }
}