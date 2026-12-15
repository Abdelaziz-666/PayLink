package com.paylink.integration.hardcases;

import com.paylink.billerintegration.domain.adapter.BillerAdapter;
import com.paylink.billerintegration.domain.adapter.BillerAdapterFactory;
import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchCommand;
import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchResult;
import com.paylink.shared.ports.BillerGatewayPort.DispatchOutcome;
import com.paylink.shared.ports.BillerInquiryPort.BillerInquiryCommand;
import com.paylink.shared.ports.BillerInquiryPort.BillerInquiryResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(HC08_NewBillerModifiabilityTest.GasCoTestConfig.class)
class HC08_NewBillerModifiabilityTest {

    @Autowired
    private BillerAdapterFactory adapterFactory;

    @Test
    void addingNewBillerAdapterShouldWorkWithoutModifyingExistingCode() {
        assertThat(adapterFactory.supports("ELECTROCO")).isTrue();
        assertThat(adapterFactory.supports("AQUACO")).isTrue();
        assertThat(adapterFactory.supports("TOPUPNET")).isTrue();

        assertThat(adapterFactory.supports("GASCO")).isTrue();

        BillerAdapter gasCo = adapterFactory.getAdapter("GASCO");
        BillerDispatchResult result = gasCo.requery("PAY-GAS-001", "GAS-TX-001", 10);

        assertThat(result.outcome()).isEqualTo(DispatchOutcome.SUCCESS);
        assertThat(result.billerTxRef()).isEqualTo("GAS-TX-001");
    }

    @TestConfiguration
    static class GasCoTestConfig {

        @Bean
        BillerAdapter gasCoAdapter() {
            return new BillerAdapter() {
                @Override
                public String supportedBillerCode() {
                    return "GASCO";
                }

                @Override
                public BillerInquiryResult inquire(BillerInquiryCommand command, int timeoutSeconds) {
                    return new BillerInquiryResult(true, "GAS-INQ-1", null, "00", "OK");
                }

                @Override
                public BillerDispatchResult dispatch(BillerDispatchCommand command, int timeoutSeconds) {
                    return new BillerDispatchResult(DispatchOutcome.SUCCESS, "GAS-TX-NEW", "00", "Settled");
                }

                @Override
                public BillerDispatchResult requery(String paymentReference, String billerTxRef, int timeoutSeconds) {
                    return new BillerDispatchResult(DispatchOutcome.SUCCESS, billerTxRef, "00", "Confirmed");
                }
            };
        }
    }
}