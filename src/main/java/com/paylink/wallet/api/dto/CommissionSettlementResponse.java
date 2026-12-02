package com.paylink.wallet.api.dto;

import com.paylink.wallet.application.TopUpService.CommissionSettlementResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CommissionSettlementResponse(
        UUID settlementEntryId,
        UUID agentId,
        UUID commissionWalletId,
        BigDecimal settledAmountEgp,
        BigDecimal remainingCommissionBalanceEgp,
        String externalReference,
        Instant settledAt
) {
    public static CommissionSettlementResponse from(CommissionSettlementResult r) {
        return new CommissionSettlementResponse(
                r.settlementEntryId(), r.agentId(), r.commissionWalletId(),
                r.settledAmountEgp(), r.remainingCommissionBalanceEgp(),
                r.externalReference(), r.settledAt()
        );
    }
}