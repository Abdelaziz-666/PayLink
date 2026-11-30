package com.paylink.shared.ports;

import com.paylink.shared.domain.vo.Money;
import java.util.Map;
import java.util.UUID;

public interface BillerGatewayPort {

    BillerDispatchResult dispatchPayment(BillerDispatchCommand command);

    BillerDispatchResult requeryPayment(UUID billerId, String paymentReference, String billerTxRef);

    enum DispatchOutcome {
        SUCCESS, FAILURE, TIMEOUT, ASYNC_ACCEPTED
    }

    record BillerDispatchCommand(
            UUID paymentId,
            String paymentReference,
            String requestReference,
            UUID billerId,
            String serviceCode,
            String billerAccountRef,
            Map<String, String> inputPayload,
            Money principalAmount
    ) {}

    record BillerDispatchResult(
            DispatchOutcome outcome,
            String billerTxRef,
            String responseCode,
            String responseMessage
    ) {}
}