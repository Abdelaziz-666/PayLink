// SupportAccountController.java
package com.paylink.account.api;

import com.paylink.account.api.dto.AccountBlockResponse;
import com.paylink.account.api.dto.BlockUserRequest;
import com.paylink.account.api.dto.UnblockResponse;
import com.paylink.account.api.dto.UnblockUserRequest;
import com.paylink.account.application.AccountBlockService;
import com.paylink.account.infrastructure.persistence.AccountBlockEntity;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/support/accounts")
public class SupportAccountController {

    private final AccountBlockService accountBlockService;

    public SupportAccountController(AccountBlockService accountBlockService) {
        this.accountBlockService = accountBlockService;
    }

    @PostMapping("/{userId}/block")
    public ResponseEntity<AccountBlockResponse> blockUser(@PathVariable UUID userId, @Valid @RequestBody BlockUserRequest req) {
        String trigger = (req.triggerType() == null || req.triggerType().isBlank()) ? "MANUAL_SUPPORT" : req.triggerType();
        AccountBlockEntity saved = accountBlockService.blockUser(userId, req.actorUserId(), trigger, req.reason(), req.durationMinutes());
        return ResponseEntity.ok(AccountBlockResponse.from(saved));
    }

    @PostMapping("/{userId}/unblock")
    public ResponseEntity<UnblockResponse> unblockUser(@PathVariable UUID userId, @Valid @RequestBody UnblockUserRequest req) {
        accountBlockService.unblockUser(userId, req.supportUserId());
        return ResponseEntity.ok(new UnblockResponse(userId, "ACTIVE"));
    }

    @GetMapping("/{userId}/blocks")
    public ResponseEntity<List<AccountBlockResponse>> getBlockHistory(@PathVariable UUID userId) {
        List<AccountBlockResponse> history = accountBlockService.getBlockHistory(userId).stream()
                .map(AccountBlockResponse::from)
                .toList();
        return ResponseEntity.ok(history);
    }
}