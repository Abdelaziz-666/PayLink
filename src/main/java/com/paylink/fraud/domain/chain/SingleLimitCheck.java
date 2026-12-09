package com.paylink.fraud.domain.chain;

import com.paylink.shared.ports.AccountCompliancePort.CustomerTierSnapshot;
import com.paylink.shared.ports.FraudCheckPort.FraudCheckResult;

/**
 * Rejects a payment whose total (bill + fee) is above the single-payment limit (FR-18).
 * The total is used because of assumption A-05 in the requirements.
 */
public class SingleLimitCheck extends FraudCheckHandler {

    @Override
    protected FraudCheckResult check(FraudCheckContext context) {
        CustomerTierSnapshot tier = context.tier();
        if (tier == null) {
            return FraudCheckResult.pass();
        }
        if (context.totalAmount().isGreaterThan(tier.maxSinglePayment())) {
            return FraudCheckResult.reject(
                    "Payment total of " + context.totalAmount().amount()
                            + " EGP exceeds single transaction limit of " + tier.maxSinglePayment().amount() + " EGP",
                    false);
        }
        return FraudCheckResult.pass();
    }
}
