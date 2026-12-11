package com.paylink.pricing.application;

import com.paylink.pricing.domain.model.FeeBreakdown;
import com.paylink.pricing.domain.model.FeePromotion;
import com.paylink.pricing.domain.model.ServiceFeeConfig;
import com.paylink.pricing.domain.strategy.FeeCalculatorService;
import com.paylink.pricing.domain.strategy.FixedFeeStrategy;
import com.paylink.pricing.domain.strategy.PercentageMinFeeStrategy;
import com.paylink.pricing.domain.strategy.TieredFeeStrategy;
import com.paylink.pricing.infrastructure.persistence.PromotionEntity;
import com.paylink.pricing.infrastructure.persistence.PromotionRepository;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.FeeCalculatorPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The pricing module's entry point for the rest of the system.
 * Implementing FeeCalculatorPort makes this bean replace the fake fallback in MissingPortsFallbackConfig.
 */
@Service
public class PricingService implements FeeCalculatorPort {

    private final PricingCatalogReader catalogReader;
    private final PromotionRepository promotionRepository;
    private final FeeCalculatorService feeCalculator = new FeeCalculatorService(List.of(
            new FixedFeeStrategy(),
            new PercentageMinFeeStrategy(),
            new TieredFeeStrategy()
    ));

    public PricingService(PricingCatalogReader catalogReader, PromotionRepository promotionRepository) {
        this.catalogReader = catalogReader;
        this.promotionRepository = promotionRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public FeeCalculationResult calculate(
            UUID billerId,
            UUID serviceId,
            Money principalAmount,
            boolean isAgentAssisted,
            Instant at
    ) {
        ServiceFeeConfig config = catalogReader.loadServiceFeeConfig(billerId, serviceId);
        List<FeePromotion> promotions = promotionRepository.findByBillerIdAndActiveTrue(billerId).stream()
                .map(PromotionEntity::toDomain)
                .toList();

        FeeBreakdown breakdown = feeCalculator.calculate(principalAmount, config, billerId, serviceId, promotions, at);

        Money commission = isAgentAssisted ? commissionFor(breakdown.finalFee()) : Money.zero();
        return new FeeCalculationResult(breakdown.finalFee(), commission, breakdown.appliedPromotionId());
    }

    /**
     * Commission is a share of the fee the customer actually pays (after any promotion).
     * The rate must stay within [0, 1] so the commission can never exceed the fee,
     * otherwise the ledger would pay out more than it collected.
     */
    private Money commissionFor(Money fee) {
        BigDecimal rate = catalogReader.loadAgentCommissionRate();
        if (rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalStateException("Agent commission rate must be between 0 and 1, was " + rate);
        }
        return fee.multiply(rate);
    }
}
