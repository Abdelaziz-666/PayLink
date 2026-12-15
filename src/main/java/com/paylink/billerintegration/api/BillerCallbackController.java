package com.paylink.billerintegration.api;

import com.paylink.billerintegration.api.dto.TopUpNetCallbackDtos.*;
import com.paylink.billerintegration.application.BillerCallbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/callbacks")
@Tag(name = "Biller Callbacks", description = "Asynchronous webhook endpoints for external billers (FR-14)")
public class BillerCallbackController {

    private final BillerCallbackService callbackService;

    public BillerCallbackController(BillerCallbackService callbackService) {
        this.callbackService = callbackService;
    }

    @PostMapping("/topupnet")
    @Operation(summary = "Receive asynchronous payment result callback from TopUpNet (FR-14, Hard Case #6)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Callback acknowledged (processed or duplicate ignored)"),
            @ApiResponse(responseCode = "400", description = "Invalid callback payload")
    })
    public ResponseEntity<CallbackAckResponse> receiveTopUpNetCallback(
            @Valid @RequestBody TopUpNetCallbackRequest request
    ) {
        var outcome = callbackService.handleAsyncCallback(
                "TOPUPNET", request.eventId(), request.paymentReference(),
                request.providerRef(), request.status(), request.reason()
        );
        return ResponseEntity.ok(new CallbackAckResponse(outcome.status(), outcome.duplicate(), outcome.message()));
    }
}