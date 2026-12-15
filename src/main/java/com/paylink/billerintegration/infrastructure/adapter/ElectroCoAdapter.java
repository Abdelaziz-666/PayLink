package com.paylink.billerintegration.infrastructure.adapter;

import com.paylink.billerintegration.domain.adapter.BillerAdapter;
import com.paylink.billerintegration.infrastructure.config.BillerIntegrationConfig;
import com.paylink.billerintegration.infrastructure.config.BillerIntegrationProperties;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.BillerGatewayPort.*;
import com.paylink.shared.ports.BillerInquiryPort.*;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class ElectroCoAdapter implements BillerAdapter {

    private final BillerIntegrationProperties properties;

    public ElectroCoAdapter(BillerIntegrationProperties properties) {
        this.properties = properties;
    }

    @Override
    public String supportedBillerCode() {
        return "ELECTROCO";
    }

    @Override
    @SuppressWarnings("unchecked")
    public BillerInquiryResult inquire(BillerInquiryCommand command, int timeoutSeconds) {
        RestClient client = BillerIntegrationConfig.buildRestClient(properties.getElectrocoUrl(), timeoutSeconds);
        try {
            Map<String, Object> resp = client.get()
                    .uri("/api/v1/bills/{meter}", command.billerAccountRef())
                    .retrieve()
                    .body(Map.class);
            if (resp == null || resp.get("amountEgp") == null) {
                return new BillerInquiryResult(false, null, null, "ELC_EMPTY", "Empty response from ElectroCo");
            }
            BigDecimal amount = new BigDecimal(resp.get("amountEgp").toString());
            return new BillerInquiryResult(true, String.valueOf(resp.get("inquiryRef")), Money.ofEgp(amount), "200", "OK");
        } catch (ResourceAccessException ex) {
            return new BillerInquiryResult(false, null, null, "ELC_TIMEOUT", "ElectroCo inquiry timed out");
        } catch (RestClientResponseException ex) {
            return new BillerInquiryResult(false, null, null, String.valueOf(ex.getStatusCode().value()), ex.getResponseBodyAsString());
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public BillerDispatchResult dispatch(BillerDispatchCommand command, int timeoutSeconds) {
        RestClient client = BillerIntegrationConfig.buildRestClient(properties.getElectrocoUrl(), timeoutSeconds);
        Map<String, Object> body = Map.of(
                "paymentReference", command.paymentReference(),
                "meterNumber", command.billerAccountRef(),
                "amountEgp", command.principalAmount().amount()
        );
        try {
            Map<String, Object> resp = client.post()
                    .uri("/api/v1/payments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);

            if (resp != null && "PAID".equalsIgnoreCase(String.valueOf(resp.get("status")))) {
                return new BillerDispatchResult(
                        DispatchOutcome.SUCCESS,
                        String.valueOf(resp.get("billerTxRef")),
                        String.valueOf(resp.getOrDefault("code", "00")),
                        String.valueOf(resp.getOrDefault("message", "Paid"))
                );
            }
            return new BillerDispatchResult(DispatchOutcome.FAILURE, null, "ELC_REJECTED", "ElectroCo did not confirm payment");
        } catch (ResourceAccessException ex) {
            return new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "TIMEOUT", "ElectroCo timed out after " + timeoutSeconds + "s");
        } catch (RestClientResponseException ex) {
            return new BillerDispatchResult(DispatchOutcome.FAILURE, null, String.valueOf(ex.getStatusCode().value()), ex.getResponseBodyAsString());
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public BillerDispatchResult requery(String paymentReference, String billerTxRef, int timeoutSeconds) {
        RestClient client = BillerIntegrationConfig.buildRestClient(properties.getElectrocoUrl(), timeoutSeconds);
        try {
            Map<String, Object> resp = client.get()
                    .uri("/api/v1/payments/{ref}", paymentReference)
                    .retrieve()
                    .body(Map.class);
            if (resp != null && "PAID".equalsIgnoreCase(String.valueOf(resp.get("status")))) {
                return new BillerDispatchResult(DispatchOutcome.SUCCESS, String.valueOf(resp.get("billerTxRef")), "00", "Confirmed on requery");
            }
            return new BillerDispatchResult(DispatchOutcome.FAILURE, null, "ELC_NOT_PAID", "Payment not confirmed");
        } catch (ResourceAccessException ex) {
            return new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "TIMEOUT", "ElectroCo requery timed out");
        } catch (RestClientResponseException ex) {
            return new BillerDispatchResult(DispatchOutcome.FAILURE, null, String.valueOf(ex.getStatusCode().value()), ex.getResponseBodyAsString());
        }
    }
}