package com.paylink.shared.config;

import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.BillerGatewayPort;
import com.paylink.shared.ports.BillerInquiryPort;
import com.paylink.shared.ports.FeeCalculatorPort;
import com.paylink.shared.ports.FraudCheckPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.UUID;

@Configuration
public class MissingPortsFallbackConfig {

    @Bean
    @ConditionalOnMissingBean(FraudCheckPort.class)
    public FraudCheckPort fallbackFraudCheckPort() {
        return command -> FraudCheckPort.FraudCheckResult.pass();
    }

    @Bean
    @ConditionalOnMissingBean(FeeCalculatorPort.class)
    public FeeCalculatorPort fallbackFeeCalculatorPort() {
        return (billerId, serviceId, principalAmount, isAgentAssisted, at) -> {
            Money fee = Money.ofEgp("2.50");
            Money commission = isAgentAssisted ? fee.multiply(new BigDecimal("0.40")) : Money.zero();
            return new FeeCalculatorPort.FeeCalculationResult(fee, commission, null);
        };
    }

    @Bean
    @ConditionalOnMissingBean(BillerGatewayPort.class)
    public BillerGatewayPort fallbackBillerGatewayPort() {
        return new BillerGatewayPort() {
            @Override
            public BillerDispatchResult dispatchPayment(BillerDispatchCommand command) {
                return new BillerDispatchResult(
                        DispatchOutcome.SUCCESS,
                        "EXT-" + UUID.randomUUID().toString().substring(0, 8),
                        "200",
                        "Payment settled"
                );
            }

            @Override
            public BillerDispatchResult requeryPayment(UUID billerId, String paymentReference, String billerTxRef) {
                return new BillerDispatchResult(
                        DispatchOutcome.SUCCESS,
                        billerTxRef,
                        "200",
                        "Confirmed on requery"
                );
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean(BillerInquiryPort.class)
    public BillerInquiryPort fallbackBillerInquiryPort() {
        return command -> new BillerInquiryPort.BillerInquiryResult(
                true,
                "INQ-" + UUID.randomUUID().toString().substring(0, 8),
                Money.ofEgp("350.00"),
                "200",
                "Fallback inquiry response"
        );
    }
}