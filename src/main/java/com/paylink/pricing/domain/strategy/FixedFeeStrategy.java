package com.paylink.pricing.domain.strategy;

import com.paylink.pricing.domain.model.FeeModelType;
import com.paylink.pricing.domain.model.ServiceFeeConfig;
import com.paylink.shared.domain.vo.Money;

/** Same fee for every amount (e.g. 2.50 EGP for electricity and water). */
public class FixedFeeStrategy implements FeeCalculationStrategy {

    @Override
    public FeeModelType supportedType() {
        return FeeModelType.FIXED;
    }

    @Override
    public Money calculate(Money principalAmount, ServiceFeeConfig config) {
        return Money.ofEgp(config.baseFeeValue());
    }
}
