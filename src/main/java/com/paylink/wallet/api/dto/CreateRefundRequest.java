package com.paylink.wallet.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateRefundRequest(
        @NotBlank(message = "paymentReference is required") String paymentReference,
        @NotNull(message = "requestedByUserId is required") UUID requestedByUserId,
        @NotBlank(message = "reason is required") String reason
) {}