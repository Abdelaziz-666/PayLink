package com.paylink.billercatalog.domain.model;

import com.paylink.billercatalog.domain.exception.BillerCatalogException;
import com.paylink.shared.domain.vo.Money;

import java.util.Objects;
import java.util.UUID;

public record FeeTier(
        UUID tierId,
        UUID serviceId,
        Money upToAmount,
        Money feeAmount
) {
    public FeeTier {
        Objects.requireNonNull(upToAmount, "upToAmount is required");
        Objects.requireNonNull(feeAmount, "feeAmount is required");
        if (!upToAmount.isPositive()) {
            throw BillerCatalogException.invalidInput("Fee tier upper bound must be positive");
        }
        if (feeAmount.isLessThan(Money.zero())) {
            throw BillerCatalogException.invalidInput("Fee amount cannot be negative");
        }
        tierId = tierId != null ? tierId : UUID.randomUUID();
    }
}