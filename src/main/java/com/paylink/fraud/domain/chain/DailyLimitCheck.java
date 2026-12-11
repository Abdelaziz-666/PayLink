package com.paylink.fraud.domain.chain;

import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AccountCompliancePort.CustomerTierSnapshot;
import com.paylink.shared.ports.FraudCheckPort.FraudCheckResult;

import java.time.Instant;
import java.time.ZoneId;

/**
 * Rejects the payment if today's total spending plus this payment is above the customer's daily limit (FR-18).
 * "Today" starts at midnight in the configured time zone (Africa/Cairo), not in UTC.
 */
public class DailyLimitCheck extends FraudCheckHandler {

    private static final String DEFAULT_TIME_ZONE = "Africa/Cairo";

    @Override
    protected FraudCheckResult check(FraudCheckContext context) {
        CustomerTierSnapshot tier = context.tier();
        if (tier == null) {
            return FraudCheckResult.pass();
        }

        ZoneId zone = ZoneId.of(tier.dailyLimitTimezone() != null ? tier.dailyLimitTimezone() : DEFAULT_TIME_ZONE);
        Instant dayStart = context.now().atZone(zone).toLocalDate().atStartOfDay(zone).toInstant();

        Money spentToday = context.dataSource().totalSpentSince(context.customerId(), dayStart);
        if (spentToday.add(context.totalAmount()).isGreaterThan(tier.dailyPaymentLimit())) {
            context.dataSource().recordDailyLimitBreach(context.customerId());
            return FraudCheckResult.reject(
                    "Daily payment limit of " + tier.dailyPaymentLimit().amount() + " EGP exceeded", false);
        }
        return FraudCheckResult.pass();
    }
}
