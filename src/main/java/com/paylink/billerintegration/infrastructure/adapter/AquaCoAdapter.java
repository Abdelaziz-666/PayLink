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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class AquaCoAdapter implements BillerAdapter {

    private final BillerIntegrationProperties properties;

    public AquaCoAdapter(BillerIntegrationProperties properties) {
        this.properties = properties;
    }

    @Override
    public String supportedBillerCode() {
        return "AQUACO";
    }

    @Override
    public BillerInquiryResult inquire(BillerInquiryCommand command, int timeoutSeconds) {
        String xmlBody = """
                <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
                  <soap:Body>
                    <BillInquiryRequest>
                      <SubscriptionId>%s</SubscriptionId>
                    </BillInquiryRequest>
                  </soap:Body>
                </soap:Envelope>
                """.formatted(escapeXml(command.billerAccountRef()));

        try {
            String resp = postSoap(xmlBody, timeoutSeconds);
            if ("OK".equalsIgnoreCase(extractTag(resp, "Status"))) {
                String ref = extractTag(resp, "WaterInquiryId");
                BigDecimal due = new BigDecimal(extractTag(resp, "DueAmount"));
                return new BillerInquiryResult(true, ref, Money.ofEgp(due), "00", "OK");
            }
            return new BillerInquiryResult(false, null, null,
                    extractTag(resp, "ErrorCode"), extractTag(resp, "ErrorMessage"));
        } catch (ResourceAccessException ex) {
            return new BillerInquiryResult(false, null, null, "AQUA_TIMEOUT", "AquaCo inquiry timed out");
        } catch (RestClientResponseException ex) {
            return new BillerInquiryResult(false, null, null, String.valueOf(ex.getStatusCode().value()), ex.getResponseBodyAsString());
        }
    }

    @Override
    public BillerDispatchResult dispatch(BillerDispatchCommand command, int timeoutSeconds) {
        String xmlBody = """
                <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
                  <soap:Body>
                    <PayWaterBillRequest>
                      <SubscriptionId>%s</SubscriptionId>
                      <ExternalPaymentRef>%s</ExternalPaymentRef>
                      <PaidAmount>%s</PaidAmount>
                    </PayWaterBillRequest>
                  </soap:Body>
                </soap:Envelope>
                """.formatted(
                escapeXml(command.billerAccountRef()),
                escapeXml(command.paymentReference()),
                command.principalAmount().amount().toPlainString()
        );

        try {
            String resp = postSoap(xmlBody, timeoutSeconds);
            if ("CONFIRMED".equalsIgnoreCase(extractTag(resp, "Result"))) {
                return new BillerDispatchResult(
                        DispatchOutcome.SUCCESS,
                        extractTag(resp, "AquaReceiptNo"),
                        extractTag(resp, "ErrorCode"),
                        extractTag(resp, "ErrorMessage")
                );
            }
            return new BillerDispatchResult(
                    DispatchOutcome.FAILURE,
                    null,
                    extractTag(resp, "ErrorCode"),
                    extractTag(resp, "ErrorMessage")
            );
        } catch (ResourceAccessException ex) {
            return new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "TIMEOUT", "AquaCo timed out after " + timeoutSeconds + "s");
        } catch (RestClientResponseException ex) {
            return new BillerDispatchResult(DispatchOutcome.FAILURE, null, String.valueOf(ex.getStatusCode().value()), ex.getResponseBodyAsString());
        }
    }

    @Override
    public BillerDispatchResult requery(String paymentReference, String billerTxRef, int timeoutSeconds) {
        String xmlBody = """
                <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
                  <soap:Body>
                    <QueryPaymentStatusRequest>
                      <ExternalPaymentRef>%s</ExternalPaymentRef>
                    </QueryPaymentStatusRequest>
                  </soap:Body>
                </soap:Envelope>
                """.formatted(escapeXml(paymentReference));

        try {
            String resp = postSoap(xmlBody, timeoutSeconds);
            if ("CONFIRMED".equalsIgnoreCase(extractTag(resp, "Result"))) {
                return new BillerDispatchResult(DispatchOutcome.SUCCESS, extractTag(resp, "AquaReceiptNo"), "00", "Confirmed on requery");
            }
            return new BillerDispatchResult(DispatchOutcome.FAILURE, null, extractTag(resp, "ErrorCode"), extractTag(resp, "ErrorMessage"));
        } catch (ResourceAccessException ex) {
            return new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "TIMEOUT", "AquaCo requery timed out");
        }
    }

    private String postSoap(String xmlBody, int timeoutSeconds) {
        RestClient client = BillerIntegrationConfig.buildRestClient(properties.getAquacoUrl(), timeoutSeconds);
        return client.post()
                .uri("/soap")
                .contentType(MediaType.APPLICATION_XML)
                .body(xmlBody)
                .retrieve()
                .body(String.class);
    }

    static String extractTag(String xml, String tag) {
        if (xml == null) return "";
        Matcher m = Pattern.compile("<" + tag + ">([^<]*)</" + tag + ">").matcher(xml);
        return m.find() ? m.group(1).trim() : "";
    }

    private static String escapeXml(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}