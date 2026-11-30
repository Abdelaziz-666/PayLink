package com.paylink.shared.ports;

import com.paylink.shared.domain.vo.Money;
import java.time.Instant;
import java.util.UUID;

public interface FeeCalculatorPort {

    FeeCalculationResult calculate(
            UUID billerId,
            UUID serviceId,
            Money principalAmount,
            boolean isAgentAssisted,
            Instant at
    );

    record FeeCalculationResult(
            Money feeAmount,
            Money commissionAmount,
            UUID appliedPromotionId
    ) {}
}