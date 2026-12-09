package com.paylink.fraud.domain.chain;

import com.paylink.shared.ports.FraudCheckPort.FraudCheckResult;

/** Rejects the payment if the person paying, or the customer it is paid for, is blocked. */
public class AccountBlockedCheck extends FraudCheckHandler {

    @Override
    protected FraudCheckResult check(FraudCheckContext context) {
        if (context.dataSource().isUserBlocked(context.actorUserId())) {
            return FraudCheckResult.reject("Initiating user account is blocked or temporarily restricted", false);
        }
        if (context.customerId() != null
                && !context.customerId().equals(context.actorUserId())
                && context.dataSource().isUserBlocked(context.customerId())) {
            return FraudCheckResult.reject("Customer account is blocked or temporarily restricted", false);
        }
        return FraudCheckResult.pass();
    }
}
