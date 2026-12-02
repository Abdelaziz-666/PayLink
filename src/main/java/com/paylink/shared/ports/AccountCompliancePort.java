package com.paylink.shared.ports;

import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import com.paylink.shared.domain.vo.Money;

import java.util.UUID;

public interface AccountCompliancePort {

    boolean isUserBlocked(UUID userId);

    boolean isAgentActive(UUID agentId);

    CustomerTierSnapshot getCustomerTierSnapshot(UUID customerId);

    void applyTemporaryVelocityBlock(UUID userId, String reason);

    boolean recordLimitBreachAndEvaluateUpgrade(UUID customerId);

    boolean evaluateUpgradeAfterCompletedPayment(
            UUID customerId,
            long completedPaymentsCount,
            boolean allCompletedPaymentsViaMobileApp
    );

    record CustomerTierSnapshot(
            UUID customerId,
            VerificationLevel verificationLevel,
            Money minPaymentAmount,
            Money maxSinglePayment,
            Money dailyPaymentLimit,
            int velocityMaxAttempts,
            int velocityWindowSeconds,
            int tempBlockDurationMinutes,
            String dailyLimitTimezone
    ) {}
}