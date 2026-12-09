package com.paylink.pricing.domain.strategy;

import com.paylink.pricing.domain.model.FeeModelType;
import com.paylink.pricing.domain.model.FeeTier;
import com.paylink.pricing.domain.model.ServiceFeeConfig;
import com.paylink.shared.domain.vo.Money;

/** The fee depends on which amount band the bill falls into (e.g. 2 EGP up to 200, 4 EGP above). */
public class TieredFeeStrategy implements FeeCalculationStrategy {

    @Override
    public FeeModelType supportedType() {
        return FeeModelType.TIERED;
    }

    @Override
    public Money calculate(Money principalAmount, ServiceFeeConfig config) {
        if (config.tiers().isEmpty()) {
            throw new IllegalStateException("TIERED service has no fee tiers configured");
        }
        // tiers are sorted ascending, so the first band that contains the amount wins.
        for (FeeTier tier : config.tiers()) {
            if (!principalAmount.isGreaterThan(tier.upToAmount())) {
                return tier.feeAmount();
            }
        }
        throw new IllegalArgumentException(
                "Amount " + principalAmount.amount() + " is above the highest fee tier"
        );
    }
}
