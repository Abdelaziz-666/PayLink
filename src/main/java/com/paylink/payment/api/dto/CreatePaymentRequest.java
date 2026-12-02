package com.paylink.payment.api.dto;

import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

public record CreatePaymentRequest(
        UUID customerId,
        @NotNull(message = "initiatedByUserId is required")
        UUID initiatedByUserId,
        UUID agentId,
        @NotNull(message = "billerId is required")
        UUID billerId,
        @NotNull(message = "serviceId is required")
        UUID serviceId,
        @NotBlank(message = "serviceCode is required")
        String serviceCode,
        UUID inquiryId,
        @NotNull(message = "channel is required")
        PaymentChannel channel,
        boolean cashCollected,
        @NotBlank(message = "billerAccountRef is required")
        String billerAccountRef,
        Map<String, String> inputPayload,
        @NotNull(message = "principalAmountEgp is required")
        @DecimalMin(value = "0.01", message = "principalAmountEgp must be greater than zero")
        BigDecimal principalAmountEgp
) {
}