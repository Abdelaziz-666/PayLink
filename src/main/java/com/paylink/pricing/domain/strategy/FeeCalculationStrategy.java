package com.paylink.pricing.domain.strategy;

import com.paylink.pricing.domain.model.FeeModelType;
import com.paylink.pricing.domain.model.ServiceFeeConfig;
import com.paylink.shared.domain.vo.Money;

/**
 * Strategy pattern: one implementation per fee model (FIXED, PERCENTAGE_MIN, TIERED).
 * Implementations are pure Java: no database, no Spring.
 */
public interface FeeCalculationStrategy {

    /** Which fee model this strategy handles. Used by FeeCalculatorService to pick the right one. */
    FeeModelType supportedType();

    /** Standard fee (before any promotion) for the given bill amount. */
    Money calculate(Money principalAmount, ServiceFeeConfig config);
}
