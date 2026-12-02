package com.paylink.wallet.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.UUID;

public record SettleCommissionRequest(
        @NotNull(message = "initiatedByUserId is required") UUID initiatedByUserId,
        @NotNull(message = "amountEgp is required") @Positive(message = "amountEgp must be greater than zero") BigDecimal amountEgp,
        @NotBlank(message = "externalReference is required") String externalReference
) {}