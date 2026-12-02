package com.paylink.wallet.api;

import com.paylink.shared.domain.vo.Money;
import com.paylink.wallet.api.dto.*;
import com.paylink.wallet.application.TopUpService;
import com.paylink.wallet.application.TopUpService.CommissionSettlementResult;
import com.paylink.wallet.infrastructure.persistence.TopUpTransactionEntity;
import jakarta.validation.Valid;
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
    public ResponseEntity<TopUpResponse> topUpWallet(@PathVariable UUID walletId, @Valid @RequestBody TopUpRequest req) {
        TopUpTransactionEntity tx = topUpService.topUpWallet(
                walletId, req.initiatedByUserId(), req.fundingChannel(), Money.ofEgp(req.amountEgp()), req.externalReference()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(TopUpResponse.from(tx));
    }

    @PostMapping("/agents/{agentId}/float/replenish")
    public ResponseEntity<TopUpResponse> replenishAgentFloat(
            @PathVariable UUID agentId,
            @Valid @RequestBody ReplenishFloatRequest req
    ) {
        TopUpTransactionEntity tx = topUpService.replenishAgentFloat(
                agentId, req.initiatedByUserId(), req.fundingChannel(), Money.ofEgp(req.amountEgp()), req.externalReference()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(TopUpResponse.from(tx));
    }

    @PostMapping("/agents/{agentId}/commission/settle")
    public ResponseEntity<CommissionSettlementResponse> settleAgentCommission(
            @PathVariable UUID agentId,
            @Valid @RequestBody SettleCommissionRequest req
    ) {
        CommissionSettlementResult result = topUpService.settleAgentCommission(
                agentId, req.initiatedByUserId(), Money.ofEgp(req.amountEgp()), req.externalReference()
        );
        return ResponseEntity.ok(CommissionSettlementResponse.from(result));
    }
}