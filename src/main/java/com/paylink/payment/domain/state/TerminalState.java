package com.paylink.payment.domain.state;

import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.domain.model.PaymentTransitionRecord;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;

import java.time.Instant;
import java.util.Objects;

public final class TerminalState implements PaymentState {

    private final PaymentStatus terminalStatus;

    public TerminalState(PaymentStatus terminalStatus) {
        this.terminalStatus = Objects.requireNonNull(terminalStatus, "terminalStatus is required");
    }

    @Override
    public PaymentStatus status() {
        return terminalStatus;
    }

    @Override
    public PaymentTransitionRecord transitionTo(Payment payment, PaymentStatus targetState, String reason, Instant at) {
        throw illegalTransition(targetState);
    }

    @Override
    public boolean isTerminal() {
        return true;
    }
}