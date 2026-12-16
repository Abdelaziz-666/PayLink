package com.paylink.unit.pricing;

import com.paylink.pricing.domain.model.FeeBreakdown;
import com.paylink.pricing.domain.model.FeeModelType;
import com.paylink.pricing.domain.model.FeePromotion;
import com.paylink.pricing.domain.model.FeeTier;
import com.paylink.pricing.domain.model.ServiceFeeConfig;
import com.paylink.pricing.domain.strategy.FeeCalculatorService;
import com.paylink.pricing.domain.strategy.FixedFeeStrategy;
import com.paylink.pricing.domain.strategy.PercentageMinFeeStrategy;
import com.paylink.pricing.domain.strategy.TieredFeeStrategy;
import com.paylink.shared.domain.vo.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PricingDomainTest {

    private final FeeCalculatorService calculator = new FeeCalculatorService(List.of(
            new FixedFeeStrategy(),
            new PercentageMinFeeStrategy(),
            new TieredFeeStrategy()
    ));

    @Test
    void fixedFeeStrategyAppliesConstantFeeRegardlessOfPrincipal() {
        ServiceFeeConfig config = new ServiceFeeConfig(
                FeeModelType.FIXED, new BigDecimal("2.50"), Money.zero(), List.of()
        );

        assertThat(calculator.calculateStandardFee(Money.ofEgp("50.00"), config))
                .isEqualTo(Money.ofEgp("2.50"));
        assertThat(calculator.calculateStandardFee(Money.ofEgp("350.00"), config))
                .isEqualTo(Money.ofEgp("2.50"));
    }

    @Test
    void percentageMinFeeStrategyEnforcesMinimumAndHalfUpRounding() {
        ServiceFeeConfig config = new ServiceFeeConfig(
                FeeModelType.PERCENTAGE_MIN, new BigDecimal("0.015"), Money.ofEgp("1.00"), List.of()
        );

        // 50 * 1.5% = 0.75 -> clamped to minimum 1.00 EGP
        assertThat(calculator.calculateStandardFee(Money.ofEgp("50.00"), config))
                .isEqualTo(Money.ofEgp("1.00"));

        // 200 * 1.5% = 3.00 EGP
        assertThat(calculator.calculateStandardFee(Money.ofEgp("200.00"), config))
                .isEqualTo(Money.ofEgp("3.00"));

        // 133 * 1.5% = 1.995 -> HALF_UP to 2.00 EGP
        assertThat(calculator.calculateStandardFee(Money.ofEgp("133.00"), config))
                .isEqualTo(Money.ofEgp("2.00"));
    }

    @Test
    void tieredFeeStrategySortsBandsAndAppliesMatchingTier() {
        ServiceFeeConfig config = new ServiceFeeConfig(
                FeeModelType.TIERED,
                BigDecimal.ZERO,
                Money.zero(),
                List.of(
                        new FeeTier(Money.ofEgp("10000.00"), Money.ofEgp("4.00")),
                        new FeeTier(Money.ofEgp("200.00"), Money.ofEgp("2.00"))
                )
        );

        assertThat(calculator.calculateStandardFee(Money.ofEgp("200.00"), config))
                .isEqualTo(Money.ofEgp("2.00"));
        assertThat(calculator.calculateStandardFee(Money.ofEgp("200.01"), config))
                .isEqualTo(Money.ofEgp("4.00"));
        assertThatThrownBy(() -> calculator.calculateStandardFee(Money.ofEgp("10000.01"), config))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tieredFeeStrategyRejectsEmptyTierConfiguration() {
        ServiceFeeConfig emptyTierConfig = new ServiceFeeConfig(
                FeeModelType.TIERED, BigDecimal.ZERO, Money.zero(), List.of()
        );

        assertThatThrownBy(() -> calculator.calculateStandardFee(Money.ofEgp("100.00"), emptyTierConfig))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void activeZeroFeePromotionSetsFinalFeeToZeroAndRevertsAfterExpiration() {
        UUID billerId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        UUID promoId = UUID.randomUUID();
        Instant start = Instant.parse("2026-12-01T00:00:00Z");
        Instant end = Instant.parse("2026-12-31T00:00:00Z");

        ServiceFeeConfig config = new ServiceFeeConfig(
                FeeModelType.FIXED, new BigDecimal("2.50"), Money.zero(), List.of()
        );
        FeePromotion promo = new FeePromotion(
                promoId, billerId, null, new BigDecimal("100"), start, end, true
        );

        FeeBreakdown duringPromo = calculator.calculate(
                Money.ofEgp("350.00"), config, billerId, serviceId, List.of(promo),
                Instant.parse("2026-12-15T12:00:00Z")
        );
        assertThat(duringPromo.hasPromotion()).isTrue();
        assertThat(duringPromo.appliedPromotionId()).isEqualTo(promoId);
        assertThat(duringPromo.standardFee()).isEqualTo(Money.ofEgp("2.50"));
        assertThat(duringPromo.finalFee()).isEqualTo(Money.zero());
        assertThat(duringPromo.discountAmount()).isEqualTo(Money.ofEgp("2.50"));
        assertThat(duringPromo.totalAmount()).isEqualTo(Money.ofEgp("350.00"));

        // After promotion expires (endAt is exclusive)
        FeeBreakdown afterPromo = calculator.calculate(
                Money.ofEgp("350.00"), config, billerId, serviceId, List.of(promo), end
        );
        assertThat(afterPromo.hasPromotion()).isFalse();
        assertThat(afterPromo.finalFee()).isEqualTo(Money.ofEgp("2.50"));
        assertThat(afterPromo.totalAmount()).isEqualTo(Money.ofEgp("352.50"));
    }

    @Test
    void multipleEligiblePromotionsSelectSingleMostBeneficialWithoutStacking() {
        UUID billerId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        UUID promoHalf = UUID.randomUUID();
        UUID promoFull = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-15T12:00:00Z");
        Instant start = now.minusSeconds(3600);
        Instant end = now.plusSeconds(3600);

        ServiceFeeConfig config = new ServiceFeeConfig(
                FeeModelType.FIXED, new BigDecimal("4.00"), Money.zero(), List.of()
        );

        FeePromotion fiftyPercent = new FeePromotion(
                promoHalf, billerId, serviceId, new BigDecimal("50"), start, end, true
        );
        FeePromotion hundredPercent = new FeePromotion(
                promoFull, billerId, null, new BigDecimal("100"), start, end, true
        );
        FeePromotion inactive = new FeePromotion(
                UUID.randomUUID(), billerId, null, new BigDecimal("100"), start, end, false
        );
        FeePromotion otherBiller = new FeePromotion(
                UUID.randomUUID(), UUID.randomUUID(), null, new BigDecimal("100"), start, end, true
        );
        FeePromotion otherService = new FeePromotion(
                UUID.randomUUID(), billerId, UUID.randomUUID(), new BigDecimal("100"), start, end, true
        );

        FeeBreakdown breakdown = calculator.calculate(
                Money.ofEgp("500.00"), config, billerId, serviceId,
                List.of(inactive, otherBiller, otherService, fiftyPercent, hundredPercent), now
        );

        assertThat(breakdown.appliedPromotionId()).isEqualTo(promoFull);
        assertThat(breakdown.finalFee()).isEqualTo(Money.zero());
    }

    @Test
    void validatesDomainInvariantsForCalculatorAndModels() {
        assertThatThrownBy(() -> new FeeCalculatorService(List.of(new FixedFeeStrategy(), new FixedFeeStrategy())))
                .isInstanceOf(IllegalArgumentException.class);

        FeeCalculatorService fixedOnly = new FeeCalculatorService(List.of(new FixedFeeStrategy()));
        ServiceFeeConfig pctConfig = new ServiceFeeConfig(
                FeeModelType.PERCENTAGE_MIN, new BigDecimal("0.015"), Money.ofEgp("1.00"), List.of()
        );
        assertThatThrownBy(() -> fixedOnly.calculateStandardFee(Money.ofEgp("100.00"), pctConfig))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> calculator.calculateStandardFee(Money.zero(), pctConfig))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new ServiceFeeConfig(
                FeeModelType.FIXED, new BigDecimal("-1.00"), Money.zero(), List.of()
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new FeeTier(Money.zero(), Money.ofEgp("2.00")))
                .isInstanceOf(IllegalArgumentException.class);

        Instant now = Instant.now();
        assertThatThrownBy(() -> new FeePromotion(
                UUID.randomUUID(), UUID.randomUUID(), null, BigDecimal.ZERO, now, now.plusSeconds(60), true
        )).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FeePromotion(
                UUID.randomUUID(), UUID.randomUUID(), null, new BigDecimal("10"), now, now, true
        )).isInstanceOf(IllegalArgumentException.class);
    }
}