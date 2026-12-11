package com.paylink.pricing.domain.model;

import com.paylink.shared.domain.vo.Money;

import java.util.Objects;

/**
 * One row of fee_tiers: any amount up to (and including) upToAmount pays feeAmount.
 */
public record FeeTier(Money upToAmount, Money feeAmount) {

    public FeeTier {
        Objects.requireNonNull(upToAmount, "upToAmount cannot be null");
        Objects.requireNonNull(feeAmount, "feeAmount cannot be null");
        if (!upToAmount.isPositive()) {
            throw new IllegalArgumentException("Tier upper bound must be greater than zero");
        }
    }
}
