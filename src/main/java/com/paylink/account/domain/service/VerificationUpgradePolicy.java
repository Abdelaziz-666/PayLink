package com.paylink.account.domain.service;

import com.paylink.account.domain.model.CustomerProfile;
import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import com.paylink.shared.domain.vo.Money;

import java.time.Instant;
import java.util.Objects;

public class VerificationUpgradePolicy {

    private static final long MIN_COMPLETED_APP_PAYMENTS_FOR_UPGRADE = 25L;
    private static final int MIN_BREACHES_FOR_UPGRADE = 5;

    public boolean evaluateAndApply(
            CustomerProfile profile,
            long completedPaymentsCount,
            boolean allCompletedPaymentsViaMobileApp,
            Money configuredVerifiedDailyLimit,
            Instant now
    ) {
        Objects.requireNonNull(profile, "profile cannot be null");
        if (profile.getVerificationLevel() == VerificationLevel.VERIFIED) {
            return false;
        }

        boolean eligibleViaMobileUsage =
                completedPaymentsCount > MIN_COMPLETED_APP_PAYMENTS_FOR_UPGRADE && allCompletedPaymentsViaMobileApp;
        boolean eligibleViaLimitBreaches = profile.getLimitExceededCount() > MIN_BREACHES_FOR_UPGRADE;

        if (eligibleViaMobileUsage || eligibleViaLimitBreaches) {
            profile.upgradeToVerified(configuredVerifiedDailyLimit, now);
            return true;
        }
        return false;
    }
}