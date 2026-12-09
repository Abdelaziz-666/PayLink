package com.paylink.pricing.domain.strategy;

import com.paylink.pricing.domain.model.FeeModelType;
import com.paylink.pricing.domain.model.ServiceFeeConfig;
import com.paylink.shared.domain.vo.Money;

/** A percentage of the bill amount, but never less than the minimum fee (e.g. 1.5%, min 1 EGP). */
public class PercentageMinFeeStrategy implements FeeCalculationStrategy {

    @Override
    public FeeModelType supportedType() {
        return FeeModelType.PERCENTAGE_MIN;
    }

    @Override
    public Money calculate(Money principalAmount, ServiceFeeConfig config) {
        // One multiply only: Money rounds HALF_UP to 2 decimals on construction (rule A-23).
        Money percentageFee = principalAmount.multiply(config.baseFeeValue());
        return percentageFee.isLessThan(config.minFee()) ? config.minFee() : percentageFee;
    }
}
