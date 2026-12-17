package com.paylink.billerintegration.infrastructure.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class ElectroCoAdapter implements BillerAdapter {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final BillerIntegrationProperties properties;
    private final ObjectMapper objectMapper;

    public ElectroCoAdapter(BillerIntegrationProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public String supportedBillerCode() {
        return "ELECTROCO";
    }

    private boolean isV2() {
        return "v2".equalsIgnoreCase(properties.getElectrocoApiVersion());
    }

    @Override
    public BillerInquiryResult inquire(BillerInquiryCommand command, int timeoutSeconds) {
        return isV2() ? inquireV2(command, timeoutSeconds) : inquireV1(command, timeoutSeconds);
    }

    @Override
    public BillerDispatchResult dispatch(BillerDispatchCommand command, int timeoutSeconds) {
        return isV2() ? dispatchV2(command, timeoutSeconds) : dispatchV1(command, timeoutSeconds);
    }

    @Override
    public BillerDispatchResult requery(String paymentReference, String billerTxRef, int timeoutSeconds) {
        return isV2() ? requeryV2(paymentReference, timeoutSeconds) : requeryV1(paymentReference, timeoutSeconds);
    }


    @SuppressWarnings("unchecked")
    private BillerInquiryResult inquireV2(BillerInquiryCommand command, int timeoutSeconds) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("meter_id", command.billerAccountRef());

        try {
            Map<String, Object> resp = postSignedV2("/api/v2/inquiry", body, timeoutSeconds);
            if (resp == null || resp.get("due_amount_piasters") == null) {
                return new BillerInquiryResult(false, null, null, "ELC_V2_EMPTY", "Empty v2 inquiry response");
            }
            long piasters = Long.parseLong(resp.get("due_amount_piasters").toString());
            Money egp = Money.ofEgp(piastersToEgp(piasters));
            return new BillerInquiryResult(true, String.valueOf(resp.get("inquiry_token")), egp, "200", "OK");
        } catch (ResourceAccessException ex) {
            return new BillerInquiryResult(false, null, null, "ELC_TIMEOUT", "ElectroCo v2 inquiry timed out");
        } catch (RestClientResponseException ex) {
            return new BillerInquiryResult(false, null, null, String.valueOf(ex.getStatusCode().value()), ex.getResponseBodyAsString());
        } catch (RestClientException ex) {
            return new BillerInquiryResult(false, null, null, "ELC_TIMEOUT", "ElectroCo inquiry timed out");
        }
    }

    @SuppressWarnings("unchecked")
    private BillerDispatchResult dispatchV2(BillerDispatchCommand command, int timeoutSeconds) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("client_ref", command.paymentReference());
        body.put("meter_id", command.billerAccountRef());
        body.put("amount_piasters", egpToPiasters(command.principalAmount().amount()));

        try {
            Map<String, Object> resp = postSignedV2("/api/v2/settle", body, timeoutSeconds);
            if (resp != null && "SETTLED".equalsIgnoreCase(String.valueOf(resp.get("settlement_state")))) {
                return new BillerDispatchResult(
                        DispatchOutcome.SUCCESS,
                        String.valueOf(resp.get("provider_tx_id")),
                        "00",
                        "Settled via ElectroCo API v2"
                );
            }
            return new BillerDispatchResult(DispatchOutcome.FAILURE, null, "ELC_V2_DECLINED", "ElectroCo v2 declined settlement");
        } catch (ResourceAccessException ex) {
            return new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "TIMEOUT", "ElectroCo v2 timed out after " + timeoutSeconds + "s");
        } catch (RestClientResponseException ex) {
            return new BillerDispatchResult(DispatchOutcome.FAILURE, null, String.valueOf(ex.getStatusCode().value()), ex.getResponseBodyAsString());
        } catch (RestClientException ex) {
            return new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "TIMEOUT", "ElectroCo request timed out");
        }
    }

    @SuppressWarnings("unchecked")
    private BillerDispatchResult requeryV2(String paymentReference, int timeoutSeconds) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("client_ref", paymentReference);

        try {
            Map<String, Object> resp = postSignedV2("/api/v2/status", body, timeoutSeconds);
            if (resp != null && "SETTLED".equalsIgnoreCase(String.valueOf(resp.get("settlement_state")))) {
                return new BillerDispatchResult(DispatchOutcome.SUCCESS, String.valueOf(resp.get("provider_tx_id")), "00", "Confirmed via v2 requery");
            }
            return new BillerDispatchResult(DispatchOutcome.FAILURE, null, "ELC_V2_NOT_SETTLED", "Payment not settled");
        } catch (ResourceAccessException ex) {
            return new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "TIMEOUT", "ElectroCo v2 requery timed out");
        } catch (RestClientResponseException ex) {
            return new BillerDispatchResult(DispatchOutcome.FAILURE, null, String.valueOf(ex.getStatusCode().value()), ex.getResponseBodyAsString());
        } catch (RestClientException ex) {
            return new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "TIMEOUT", "ElectroCo request timed out");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> postSignedV2(String uri, Map<String, Object> payload, int timeoutSeconds) {
        String rawJson = toJson(payload);
        String signature = signHmacSha256(rawJson, properties.getElectrocoV2Secret());
        RestClient client = BillerIntegrationConfig.buildRestClient(properties.getElectrocoUrl(), timeoutSeconds);

        return client.post()
                .uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-ElectroCo-Signature", signature)
                .body(rawJson)
                .retrieve()
                .body(Map.class);
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize ElectroCo v2 payload", e);
        }
    }

    public static long egpToPiasters(BigDecimal egp) {
        return egp.multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    public static BigDecimal piastersToEgp(long piasters) {
        return BigDecimal.valueOf(piasters).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    public static String signHmacSha256(String rawBody, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 signature", e);
        }
    }


    @SuppressWarnings("unchecked")
    private BillerInquiryResult inquireV1(BillerInquiryCommand command, int timeoutSeconds) {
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
        } catch (RestClientException ex) {
            return new BillerInquiryResult(false, null, null, "ELC_TIMEOUT", "ElectroCo inquiry timed out");
        }
    }

    @SuppressWarnings("unchecked")
    private BillerDispatchResult dispatchV1(BillerDispatchCommand command, int timeoutSeconds) {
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
        } catch (RestClientException ex) {
            return new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "TIMEOUT", "ElectroCo request timed out");
        }
    }

    @SuppressWarnings("unchecked")
    private BillerDispatchResult requeryV1(String paymentReference, int timeoutSeconds) {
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
        } catch (RestClientException ex) {
            return new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "TIMEOUT", "ElectroCo request timed out");
        }
    }
}