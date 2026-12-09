package com.paylink.pricing.domain.model;

import com.paylink.shared.domain.vo.Money;

import java.util.Objects;
import java.util.UUID;

/**
 * The result of a fee calculation: what the standard fee was, what the customer
 * actually pays after any promotion, and which promotion (if any) was applied.
 */
public record FeeBreakdown(
        Money principalAmount,
        Money standardFee,
        Money finalFee,
        UUID appliedPromotionId
) {

    public FeeBreakdown {
        Objects.requireNonNull(principalAmount, "principalAmount cannot be null");
        Objects.requireNonNull(standardFee, "standardFee cannot be null");
        Objects.requireNonNull(finalFee, "finalFee cannot be null");
    }

    public boolean hasPromotion() {
        return appliedPromotionId != null;
    }

    public Money discountAmount() {
        return standardFee.subtract(finalFee);
    }

    /** Bill Amount + Fee, the number shown to the customer before confirming (US #16 Scenario 5). */
    public Money totalAmount() {
        return principalAmount.add(finalFee);
    }
}
