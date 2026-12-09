package com.paylink.pricing.domain.model;

import com.paylink.shared.domain.vo.Money;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A fee promotion for one biller (optionally limited to one service) during a time window.
 * discountPercentage = 100 means the fee becomes 0 EGP (the rule in US #24 Scenario 6).
 */
public record FeePromotion(
        UUID promotionId,
        UUID billerId,
        UUID serviceId,
        BigDecimal discountPercentage,
        Instant startAt,
        Instant endAt,
        boolean active
) {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public FeePromotion {
        Objects.requireNonNull(promotionId, "promotionId cannot be null");
        Objects.requireNonNull(billerId, "billerId cannot be null");
        Objects.requireNonNull(discountPercentage, "discountPercentage cannot be null");
        Objects.requireNonNull(startAt, "startAt cannot be null");
        Objects.requireNonNull(endAt, "endAt cannot be null");
        if (discountPercentage.signum() <= 0 || discountPercentage.compareTo(HUNDRED) > 0) {
            throw new IllegalArgumentException("discountPercentage must be in (0, 100]");
        }
        if (!endAt.isAfter(startAt)) {
            throw new IllegalArgumentException("endAt must be after startAt");
        }
    }

    /**
     * ASSUMPTION (not in the docs, confirm with the team): startAt is inclusive, endAt is exclusive.
     */
    public boolean appliesTo(UUID billerId, UUID serviceId, Instant at) {
        Objects.requireNonNull(at, "at cannot be null");
        if (!active) {
            return false;
        }
        if (!this.billerId.equals(billerId)) {
            return false;
        }
        if (this.serviceId != null && !this.serviceId.equals(serviceId)) {
            return false;
        }
        return !at.isBefore(startAt) && at.isBefore(endAt);
    }

    /** Returns the fee after the discount: fee x (100 - percentage) / 100. */
    public Money applyTo(Money fee) {
        BigDecimal remainingFactor = HUNDRED.subtract(discountPercentage).divide(HUNDRED);
        return fee.multiply(remainingFactor);
    }
}
