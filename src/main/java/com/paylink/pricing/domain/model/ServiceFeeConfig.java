package com.paylink.pricing.domain.model;

import com.paylink.shared.domain.vo.Money;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Everything a fee strategy needs to know about ONE service's fee rules.
 * It is a plain value object, so strategies never touch the database.
 *
 * baseFeeValue: the fixed amount for FIXED, or the rate (0.0150 = 1.5%) for PERCENTAGE_MIN.
 * minFee:       the minimum fee, used by PERCENTAGE_MIN.
 * tiers:        used by TIERED only (stored sorted by upper bound).
 */
public record ServiceFeeConfig(
        FeeModelType modelType,
        BigDecimal baseFeeValue,
        Money minFee,
        List<FeeTier> tiers
) {

    public ServiceFeeConfig {
        Objects.requireNonNull(modelType, "modelType cannot be null");
        Objects.requireNonNull(baseFeeValue, "baseFeeValue cannot be null");
        Objects.requireNonNull(minFee, "minFee cannot be null");
        if (baseFeeValue.signum() < 0) {
            throw new IllegalArgumentException("baseFeeValue cannot be negative");
        }
        tiers = (tiers == null ? List.<FeeTier>of() : tiers).stream()
                .sorted(Comparator.comparing((FeeTier t) -> t.upToAmount().amount()))
                .toList();
    }
}
