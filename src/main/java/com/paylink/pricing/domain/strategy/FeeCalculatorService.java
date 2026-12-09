package com.paylink.pricing.domain.strategy;

import com.paylink.pricing.domain.model.FeeBreakdown;
import com.paylink.pricing.domain.model.FeeModelType;
import com.paylink.pricing.domain.model.FeePromotion;
import com.paylink.pricing.domain.model.ServiceFeeConfig;
import com.paylink.shared.domain.vo.Money;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Picks the right strategy for a service's fee model, then applies the best eligible promotion.
 * Plain Java class (no Spring annotations), like RefundPolicyService in the wallet module.
 */
public class FeeCalculatorService {

    private final Map<FeeModelType, FeeCalculationStrategy> strategies = new EnumMap<>(FeeModelType.class);

    public FeeCalculatorService(List<FeeCalculationStrategy> strategyList) {
        Objects.requireNonNull(strategyList, "strategyList cannot be null");
        for (FeeCalculationStrategy strategy : strategyList) {
            if (strategies.put(strategy.supportedType(), strategy) != null) {
                throw new IllegalArgumentException("Duplicate strategy for " + strategy.supportedType());
            }
        }
    }

    public Money calculateStandardFee(Money principalAmount, ServiceFeeConfig config) {
        Objects.requireNonNull(principalAmount, "principalAmount cannot be null");
        Objects.requireNonNull(config, "config cannot be null");
        if (!principalAmount.isPositive()) {
            throw new IllegalArgumentException("Principal amount must be greater than zero");
        }
        FeeCalculationStrategy strategy = strategies.get(config.modelType());
        if (strategy == null) {
            throw new IllegalStateException("No fee strategy registered for " + config.modelType());
        }
        return strategy.calculate(principalAmount, config);
    }

    /**
     * Standard fee first, then the single most beneficial eligible promotion (rule A-24:
     * only one promotion per payment). On a tie, the first promotion in the list wins.
     */
    public FeeBreakdown calculate(
            Money principalAmount,
            ServiceFeeConfig config,
            UUID billerId,
            UUID serviceId,
            List<FeePromotion> promotions,
            Instant at
    ) {
        Money standardFee = calculateStandardFee(principalAmount, config);

        Money bestFee = standardFee;
        UUID appliedPromotionId = null;
        for (FeePromotion promotion : promotions == null ? List.<FeePromotion>of() : promotions) {
            if (!promotion.appliesTo(billerId, serviceId, at)) {
                continue;
            }
            Money discounted = promotion.applyTo(standardFee);
            if (discounted.isLessThan(bestFee)) {
                bestFee = discounted;
                appliedPromotionId = promotion.promotionId();
            }
        }
        return new FeeBreakdown(principalAmount, standardFee, bestFee, appliedPromotionId);
    }
}
