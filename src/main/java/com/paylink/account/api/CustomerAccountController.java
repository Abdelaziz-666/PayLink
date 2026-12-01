package com.paylink.account.api;

import com.paylink.account.api.AccountDtos.EvaluateUpgradeRequest;
import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.CustomerAccountDetails;
import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts/customers")
public class CustomerAccountController {

    public record UpgradeEvaluationResponse(boolean upgraded, VerificationLevel verificationLevel, BigDecimal dailyLimitEgp) {}

    private final AuthService authService;

    public CustomerAccountController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/{customerId}")
    public ResponseEntity<CustomerAccountDetails> getCustomerAccount(@PathVariable UUID customerId) {
        return ResponseEntity.ok(authService.getCustomerAccount(customerId));
    }

    @PostMapping("/{customerId}/evaluate-upgrade")
    public ResponseEntity<UpgradeEvaluationResponse> evaluateUpgrade(
            @PathVariable UUID customerId,
            @RequestBody EvaluateUpgradeRequest req
    ) {
        boolean upgraded = authService.evaluateVerificationUpgrade(
                customerId, req.completedPaymentsCount(), req.allCompletedViaMobileApp()
        );
        CustomerAccountDetails details = authService.getCustomerAccount(customerId);
        return ResponseEntity.ok(new UpgradeEvaluationResponse(
                upgraded, details.verificationLevel(), details.dailyLimitEgp()
        ));
    }
}