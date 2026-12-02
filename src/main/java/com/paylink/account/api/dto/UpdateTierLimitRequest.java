// 8. UpdateTierLimitRequest.java
package com.paylink.account.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.UUID;

public record UpdateTierLimitRequest(
        @NotNull(message = "adminUserId is required") UUID adminUserId,
        @NotNull @Positive BigDecimal minPaymentAmountEgp,
        @NotNull @Positive BigDecimal maxSinglePaymentEgp,
        @NotNull @Positive BigDecimal dailyPaymentLimitEgp,
        @Positive int velocityMaxAttempts,
        @Positive int velocityWindowSeconds,
        @Positive int tempBlockDurationMinutes,
        @NotNull @DecimalMin("0.0") @DecimalMax("1.0") BigDecimal agentCommissionRate
) {}