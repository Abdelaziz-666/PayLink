package com.paylink.pricing.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Body for creating a promotion and for replacing an existing one (same fields). */
public record PromotionRequest(
        @NotNull(message = "adminUserId is required") UUID adminUserId,
        @NotBlank @Size(max = 150) String name,
        @NotNull UUID billerId,
        UUID serviceId,
        @NotNull @DecimalMin("0.01") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal discountPercentage,
        @NotNull Instant startAt,
        @NotNull Instant endAt
) {}
