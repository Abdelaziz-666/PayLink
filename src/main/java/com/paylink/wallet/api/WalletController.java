package com.paylink.wallet.api;

import com.paylink.wallet.api.WalletDtos.LedgerEntryResponse;
import com.paylink.wallet.application.WalletLedgerService;
import com.paylink.wallet.application.WalletLedgerService.WalletSummary;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {

    public record LedgerVerificationResponse(UUID walletId, boolean ledgerBalanced) {}

    private final WalletLedgerService walletLedgerService;

    public WalletController(WalletLedgerService walletLedgerService) {
        this.walletLedgerService = walletLedgerService;
    }

    @GetMapping("/{walletId}")
    public ResponseEntity<WalletSummary> getWallet(@PathVariable UUID walletId) {
        return ResponseEntity.ok(walletLedgerService.getWalletSummary(walletId));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<WalletSummary>> getUserWallets(@PathVariable UUID userId) {
        return ResponseEntity.ok(walletLedgerService.getUserWallets(userId));
    }

    @GetMapping("/{walletId}/ledger")
    public ResponseEntity<List<LedgerEntryResponse>> getLedger(@PathVariable UUID walletId) {
        return ResponseEntity.ok(walletLedgerService.getLedgerEntries(walletId).stream().map(LedgerEntryResponse::from).toList());
    }

    @GetMapping("/{walletId}/verify-ledger")
    public ResponseEntity<LedgerVerificationResponse> verifyLedger(@PathVariable UUID walletId) {
        boolean balanced = walletLedgerService.verifyWalletMatchesLedger(walletId);
        return ResponseEntity.ok(new LedgerVerificationResponse(walletId, balanced));
    }
}