package com.paylink.reconciliation.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record ReconcileFileRequest(
        UUID billerId,
        String billerCode,
        @NotBlank String fileName,
        @NotNull LocalDate settlementDate,
        Boolean complete,
        @NotBlank String content,
        UUID adminUserId
) {
    public boolean isComplete() {
        return complete == null || complete;
    }
}
