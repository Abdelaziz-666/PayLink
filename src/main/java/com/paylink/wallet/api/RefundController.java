package com.paylink.wallet.api;

import com.paylink.wallet.api.WalletDtos.ApproveRefundRequest;
import com.paylink.wallet.api.WalletDtos.CreateRefundRequest;
import com.paylink.wallet.api.WalletDtos.RefundResponse;
import com.paylink.wallet.api.WalletDtos.RejectRefundRequest;
import com.paylink.wallet.application.RefundService;
import com.paylink.wallet.infrastructure.persistence.RefundRequestEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/refunds")
public class RefundController {

    private final RefundService refundService;

    public RefundController(RefundService refundService) {
        this.refundService = refundService;
    }

    @PostMapping
    public ResponseEntity<RefundResponse> createRefund(@RequestBody CreateRefundRequest req) {
        RefundRequestEntity created = refundService.createRefundRequest(
                req.paymentReference(), req.requestedByUserId(), req.reason()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(RefundResponse.from(created));
    }

    @GetMapping("/pending")
    public ResponseEntity<List<RefundResponse>> getPendingRefunds() {
        return ResponseEntity.ok(refundService.getPendingRefunds().stream().map(RefundResponse::from).toList());
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<RefundResponse>> getCustomerRefunds(@PathVariable UUID customerId) {
        return ResponseEntity.ok(refundService.getCustomerRefunds(customerId).stream().map(RefundResponse::from).toList());
    }

    @PostMapping("/{refundId}/approve")
    public ResponseEntity<RefundResponse> approveRefund(@PathVariable UUID refundId, @RequestBody ApproveRefundRequest req) {
        RefundRequestEntity approved = refundService.approveRefund(
                refundId, req.supportUserId(), req.reviewNote(), req.paymentReference(), req.agentId()
        );
        return ResponseEntity.ok(RefundResponse.from(approved));
    }

    @PostMapping("/{refundId}/reject")
    public ResponseEntity<RefundResponse> rejectRefund(@PathVariable UUID refundId, @RequestBody RejectRefundRequest req) {
        RefundRequestEntity rejected = refundService.rejectRefund(
                refundId, req.supportUserId(), req.reviewNote()
        );
        return ResponseEntity.ok(RefundResponse.from(rejected));
    }
}