package com.paylink.billerintegration.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public final class TopUpNetCallbackDtos {

    private TopUpNetCallbackDtos() {}

    @Schema(description = "Asynchronous callback payload sent by TopUpNet (FR-14)")
    public record TopUpNetCallbackRequest(
            @NotBlank @Schema(example = "TUN-EVT-1001") String eventId,
            @NotBlank @Schema(example = "PAY-2026-0001") String paymentReference,
            @Schema(example = "TUN-TX-9001") String providerRef,
            @NotBlank @Schema(example = "SUCCESS") String status,
            @Schema(example = "Mobile recharge completed") String reason
    ) {}

    @Schema(description = "Acknowledgement response for biller callbacks")
    public record CallbackAckResponse(
            String status,
            boolean duplicate,
            String message
    ) {}
}