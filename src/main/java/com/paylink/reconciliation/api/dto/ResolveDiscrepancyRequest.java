package com.paylink.reconciliation.api.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public record ResolveDiscrepancyRequest(
        UUID reviewerUserId,
        @NotBlank String resolutionNote
) {}
