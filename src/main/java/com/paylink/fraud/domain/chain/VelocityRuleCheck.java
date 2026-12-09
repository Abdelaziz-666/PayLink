package com.paylink.fraud.domain.chain;

import com.paylink.shared.ports.AccountCompliancePort.CustomerTierSnapshot;
import com.paylink.shared.ports.FraudCheckPort.FraudCheckResult;

import java.time.Instant;

/**
 * FR-19: more than N payments inside the time window blocks the account temporarily.
 * With the defaults (N = 5, window = 60s, block = 10 min): when 5 payments already exist in the window,
 * the new one would be the 6th, so it is rejected and the account is blocked. The 5th is still allowed.
 */
public class VelocityRuleCheck extends FraudCheckHandler {

    @Override
    protected FraudCheckResult check(FraudCheckContext context) {
        CustomerTierSnapshot tier = context.tier();
        if (tier == null) {
            return FraudCheckResult.pass();
        }

        Instant windowStart = context.now().minusSeconds(tier.velocityWindowSeconds());
        long recentPayments = context.dataSource().countPaymentsSince(context.customerId(), windowStart);

        if (recentPayments >= tier.velocityMaxAttempts()) {
            String reason = "More than " + tier.velocityMaxAttempts() + " payments within "
                    + tier.velocityWindowSeconds() + " seconds. Account blocked for "
                    + tier.tempBlockDurationMinutes() + " minutes";
            context.dataSource().blockForVelocity(context.customerId(), reason);
            return FraudCheckResult.reject(reason, true);
        }
        return FraudCheckResult.pass();
    }
}
