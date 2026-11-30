package com.paylink.shared.ports;

import com.paylink.shared.domain.vo.Money;
import java.util.UUID;

public interface FraudCheckPort {

    FraudCheckResult evaluate(FraudCheckCommand command);

    record FraudCheckCommand(
            UUID actorUserId,
            UUID customerId, // nullable for unregistered walk-in via agent
            Money totalAmount
    ) {}

    record FraudCheckResult(
            boolean allowed,
            String rejectionReason,
            boolean velocityBlockedTriggered
    ) {
        public static FraudCheckResult pass() {
            return new FraudCheckResult(true, null, false);
        }

        public static FraudCheckResult reject(String reason, boolean velocityBlocked) {
            return new FraudCheckResult(false, reason, velocityBlocked);
        }
    }
}