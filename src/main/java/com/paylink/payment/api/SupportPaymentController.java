package com.paylink.payment.api;

import com.paylink.payment.api.dto.SupportPaymentHistoryResponse;
import com.paylink.payment.application.PaymentQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/support/payments")
@Tag(name = "Support Payment Inspection", description = "Read-only payment timeline, biller attempts, and audit trail")
public class SupportPaymentController {

    private final PaymentQueryService PaymentQueryService;

    public SupportPaymentController(PaymentQueryService PaymentQueryService) {
        this.PaymentQueryService = PaymentQueryService;
    }

    @GetMapping("/{paymentReference}")
    @Operation(summary = "Inspect full chronological payment history for support agents (FR-20)")
    public ResponseEntity<SupportPaymentHistoryResponse> inspectPayment(@PathVariable String paymentReference) {
        return ResponseEntity.ok(
                SupportPaymentHistoryResponse.from(PaymentQueryService.getPaymentFullHistory(paymentReference))
        );
    }
}