package com.paylink.fraud.domain.chain;

import com.paylink.shared.ports.FraudCheckPort.FraudCheckResult;

/**
 * Chain of Responsibility: each handler runs ONE check. If it rejects, the chain stops and that
 * result is returned. If it passes, the request moves on to the next handler.
 * Adding a new fraud rule means writing a new handler and linking it, nothing else changes.
 */
public abstract class FraudCheckHandler {

    private FraudCheckHandler next;

    /** Links the next handler and returns it, so links can be written as a.linkWith(b).linkWith(c). */
    public FraudCheckHandler linkWith(FraudCheckHandler next) {
        this.next = next;
        return next;
    }

    public final FraudCheckResult handle(FraudCheckContext context) {
        FraudCheckResult result = check(context);
        if (!result.allowed() || next == null) {
            return result;
        }
        return next.handle(context);
    }

    /** Returns FraudCheckResult.pass() or FraudCheckResult.reject(...). */
    protected abstract FraudCheckResult check(FraudCheckContext context);
}
