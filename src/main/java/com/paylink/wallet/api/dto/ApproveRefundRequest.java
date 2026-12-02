package com.paylink.wallet.api.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ApproveRefundRequest(
        @NotNull(message = "supportUserId is required") UUID supportUserId,
        String reviewNote
) {}