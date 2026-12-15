package com.paylink.billerintegration.infrastructure.adapter;

import com.paylink.billerintegration.domain.adapter.BillerAdapter;
import com.paylink.billerintegration.infrastructure.config.BillerIntegrationConfig;
import com.paylink.billerintegration.infrastructure.config.BillerIntegrationProperties;
import com.paylink.shared.ports.BillerGatewayPort.*;
import com.paylink.shared.ports.BillerInquiryPort.*;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

@Component
public class TopUpNetAdapter implements BillerAdapter {

    private final BillerIntegrationProperties properties;

    public TopUpNetAdapter(BillerIntegrationProperties properties) {
        this.properties = properties;
    }

    @Override
    public String supportedBillerCode() {
        return "TOPUPNET";
    }

    @Override
    public BillerInquiryResult inquire(BillerInquiryCommand command, int timeoutSeconds) {
        return new BillerInquiryResult(false, null, null, "INQUIRY_UNSUPPORTED",
                "TopUpNet mobile recharge does not support live bill inquiry");
    }

    @Override
    @SuppressWarnings("unchecked")
    public BillerDispatchResult dispatch(BillerDispatchCommand command, int timeoutSeconds) {
        RestClient client = BillerIntegrationConfig.buildRestClient(properties.getTopupnetUrl(), timeoutSeconds);
        String callbackUrl = properties.getCallbackBaseUrl() + "/api/v1/callbacks/topupnet";

        Map<String, Object> body = Map.of(
                "paymentReference", command.paymentReference(),
                "mobileNumber", command.billerAccountRef(),
                "amountEgp", command.principalAmount().amount(),
                "callbackUrl", callbackUrl
        );

        try {
            Map<String, Object> resp = client.post()
                    .uri("/api/v1/topups")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);

            if (resp != null && "ACCEPTED".equalsIgnoreCase(String.valueOf(resp.get("status")))) {
                return new BillerDispatchResult(
                        DispatchOutcome.ASYNC_ACCEPTED,
                        String.valueOf(resp.get("providerRef")),
                        "202",
                        String.valueOf(resp.getOrDefault("message", "Accepted for async processing"))
                );
            }
            return new BillerDispatchResult(DispatchOutcome.FAILURE, null, "TUN_REJECTED", "TopUpNet rejected request");
        } catch (ResourceAccessException ex) {
            return new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "TIMEOUT", "TopUpNet timed out");
        } catch (RestClientResponseException ex) {
            return new BillerDispatchResult(DispatchOutcome.FAILURE, null, String.valueOf(ex.getStatusCode().value()), ex.getResponseBodyAsString());
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public BillerDispatchResult requery(String paymentReference, String billerTxRef, int timeoutSeconds) {
        RestClient client = BillerIntegrationConfig.buildRestClient(properties.getTopupnetUrl(), timeoutSeconds);
        try {
            Map<String, Object> resp = client.get()
                    .uri("/api/v1/topups/{ref}", paymentReference)
                    .retrieve()
                    .body(Map.class);
            if (resp == null) {
                return new BillerDispatchResult(DispatchOutcome.TIMEOUT, billerTxRef, "EMPTY", "Empty requery response");
            }
            String status = String.valueOf(resp.get("status"));
            if ("SUCCESS".equalsIgnoreCase(status)) {
                return new BillerDispatchResult(DispatchOutcome.SUCCESS, String.valueOf(resp.get("providerRef")), "00", "Confirmed on requery");
            }
            if ("FAILED".equalsIgnoreCase(status)) {
                return new BillerDispatchResult(DispatchOutcome.FAILURE, String.valueOf(resp.get("providerRef")), "TUN_FAILED", String.valueOf(resp.get("reason")));
            }
            return new BillerDispatchResult(DispatchOutcome.ASYNC_ACCEPTED, String.valueOf(resp.get("providerRef")), "PENDING", "Still processing");
        } catch (ResourceAccessException ex) {
            return new BillerDispatchResult(DispatchOutcome.TIMEOUT, billerTxRef, "TIMEOUT", "TopUpNet requery timed out");
        } catch (RestClientResponseException ex) {
            return new BillerDispatchResult(DispatchOutcome.FAILURE, billerTxRef, String.valueOf(ex.getStatusCode().value()), ex.getResponseBodyAsString());
        }
    }
}