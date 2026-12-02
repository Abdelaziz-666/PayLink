package com.paylink.payment.domain.state;

import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class PaymentStateRegistry {

    private static final Map<PaymentStatus, PaymentState> STATES = new EnumMap<>(PaymentStatus.class);

    static {
        STATES.put(PaymentStatus.INITIATED, new InitiatedState());
        STATES.put(PaymentStatus.FUNDS_HELD, new FundsHeldState());
        STATES.put(PaymentStatus.SENT_TO_BILLER, new SentToBillerState());
        STATES.put(PaymentStatus.UNKNOWN, new UnknownState());
        STATES.put(PaymentStatus.FAILED, new FailedState());
        STATES.put(PaymentStatus.COMPLETED, new TerminalState(PaymentStatus.COMPLETED));
        STATES.put(PaymentStatus.REJECTED, new TerminalState(PaymentStatus.REJECTED));
        STATES.put(PaymentStatus.REFUNDED, new TerminalState(PaymentStatus.REFUNDED));
    }

    private PaymentStateRegistry() {
    }

    public static PaymentState forStatus(PaymentStatus status) {
        Objects.requireNonNull(status, "status is required");
        PaymentState handler = STATES.get(status);
        if (handler == null) {
            throw new IllegalArgumentException("Unsupported payment status: " + status);
        }
        return handler;
    }
}