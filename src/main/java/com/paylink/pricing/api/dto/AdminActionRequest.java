package com.paylink.pricing.api.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AdminActionRequest(
        @NotNull(message = "adminUserId is required") UUID adminUserId
) {}
