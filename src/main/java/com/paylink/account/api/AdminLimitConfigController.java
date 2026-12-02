// AdminLimitConfigController.java
package com.paylink.account.api;

import com.paylink.account.api.dto.LimitConfigResponse;
import com.paylink.account.api.dto.UpdateTierLimitRequest;
import com.paylink.account.application.LimitConfigService;
import com.paylink.account.infrastructure.persistence.SystemLimitConfigEntity;
import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/limits")
public class AdminLimitConfigController {

    private final LimitConfigService limitConfigService;

    public AdminLimitConfigController(LimitConfigService limitConfigService) {
        this.limitConfigService = limitConfigService;
    }

    @GetMapping
    public ResponseEntity<List<LimitConfigResponse>> getAllConfigs() {
        return ResponseEntity.ok(limitConfigService.getAllConfigs().stream().map(LimitConfigResponse::from).toList());
    }

    @GetMapping("/{tier}")
    public ResponseEntity<LimitConfigResponse> getConfigByTier(@PathVariable VerificationLevel tier) {
        return ResponseEntity.ok(LimitConfigResponse.from(limitConfigService.getConfigByTier(tier)));
    }

    @PutMapping("/{tier}")
    public ResponseEntity<LimitConfigResponse> updateTierLimits(
            @PathVariable VerificationLevel tier,
            @Valid @RequestBody UpdateTierLimitRequest req
    ) {
        SystemLimitConfigEntity updated = limitConfigService.updateTierLimits(
                tier,
                req.adminUserId(),
                req.minPaymentAmountEgp(),
                req.maxSinglePaymentEgp(),
                req.dailyPaymentLimitEgp(),
                req.velocityMaxAttempts(),
                req.velocityWindowSeconds(),
                req.tempBlockDurationMinutes(),
                req.agentCommissionRate()
        );
        return ResponseEntity.ok(LimitConfigResponse.from(updated));
    }
}