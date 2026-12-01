package com.paylink.wallet.api;

import com.paylink.shared.domain.vo.Money;
import com.paylink.wallet.api.WalletDtos.TopUpRequest;
import com.paylink.wallet.api.WalletDtos.TopUpResponse;
import com.paylink.wallet.application.TopUpService;
import com.paylink.wallet.infrastructure.persistence.TopUpTransactionEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallets")
public class TopUpController {

    private final TopUpService topUpService;

    public TopUpController(TopUpService topUpService) {
        this.topUpService = topUpService;
    }

    @PostMapping("/{walletId}/top-ups")
    public ResponseEntity<TopUpResponse> topUpWallet(@PathVariable UUID walletId, @RequestBody TopUpRequest req) {
        if (req.amountEgp() == null) {
            throw new IllegalArgumentException("amountEgp is required");
        }
        TopUpTransactionEntity tx = topUpService.topUpWallet(
                walletId, req.initiatedByUserId(), req.fundingChannel(), Money.ofEgp(req.amountEgp()), req.externalReference()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(TopUpResponse.from(tx));
    }
}