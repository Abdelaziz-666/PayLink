package com.paylink.payment.api;

import com.paylink.payment.api.dto.CreatePaymentRequest;
import com.paylink.payment.api.dto.PaymentResponse;
import com.paylink.payment.application.PaymentQueryService;
import com.paylink.payment.application.PaymentService;
import com.paylink.payment.application.PaymentService.ExecutePaymentCommand;
import com.paylink.payment.application.PaymentService.PaymentExecutionResult;
import com.paylink.payment.domain.exception.PaymentNotFoundException;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.shared.domain.vo.Money;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Payments", description = "Idempotent bill payment execution and status queries")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentQueryService PaymentQueryService;

    public PaymentController(PaymentService paymentService, PaymentQueryService PaymentQueryService) {
        this.paymentService = paymentService;
        this.PaymentQueryService = PaymentQueryService;
    }

    @PostMapping
    @Operation(summary = "Execute an idempotent bill payment via customer wallet or agent float")
    public ResponseEntity<PaymentResponse> createPayment(
            @RequestHeader(name = "Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreatePaymentRequest request
    ) {
        ExecutePaymentCommand command = new ExecutePaymentCommand(
                idempotencyKey,
                request.customerId(),
                request.initiatedByUserId(),
                request.agentId(),
                request.billerId(),
                request.serviceId(),
                request.serviceCode(),
                request.inquiryId(),
                request.channel(),
                request.cashCollected(),
                request.billerAccountRef(),
                request.inputPayload(),
                Money.ofEgp(request.principalAmountEgp())
        );

        PaymentExecutionResult result = paymentService.executePayment(command);
        PaymentResponse body = PaymentResponse.from(result.payment(), result.replayed());
        HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(body);
    }

    @GetMapping("/{paymentReference}")
    @Operation(summary = "Retrieve payment details by payment reference")
    public ResponseEntity<PaymentResponse> getPayment(@PathVariable String paymentReference) {
        PaymentEntity entity = PaymentQueryService.getPaymentFullHistory(paymentReference).payment();
        if (entity == null) {
            throw new PaymentNotFoundException(paymentReference);
        }
        PaymentResponse response = new PaymentResponse(
                entity.getPaymentId(),
                entity.getPaymentReference(),
                entity.getCustomerId(),
                entity.getAgentId(),
                entity.getBillerId(),
                entity.getServiceId(),
                entity.getChannel(),
                entity.getBillerAccountRef(),
                entity.getPrincipalAmountEgp(),
                entity.getFeeAmountEgp(),
                entity.getCommissionAmountEgp(),
                entity.getTotalAmountEgp(),
                entity.getState(),
                entity.getBillerTxRef(),
                entity.getFailureReason(),
                entity.getRetryCount(),
                entity.getNextRetryAt(),
                entity.getOccurredAt(),
                entity.getUpdatedAt(),
                false
        );
        return ResponseEntity.ok(response);
    }
}