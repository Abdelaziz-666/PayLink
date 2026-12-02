// 9. LimitConfigResponse.java
package com.paylink.account.api.dto;

import com.paylink.account.infrastructure.persistence.SystemLimitConfigEntity;
import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LimitConfigResponse(
        UUID configId,
        VerificationLevel tier,
        BigDecimal minPaymentAmountEgp,
        BigDecimal maxSinglePaymentEgp,
        BigDecimal dailyPaymentLimitEgp,
        int velocityMaxAttempts,
        int velocityWindowSeconds,
        int tempBlockDurationMinutes,
        BigDecimal agentCommissionRate,
        UUID updatedByAdminId,
        Instant updatedAt
) {
    public static LimitConfigResponse from(SystemLimitConfigEntity e) {
        return new LimitConfigResponse(
                e.getConfigId(), e.getTier(), e.getMinPaymentAmountEgp(),
                e.getMaxSinglePaymentEgp(), e.getDailyPaymentLimitEgp(),
                e.getVelocityMaxAttempts(), e.getVelocityWindowSeconds(),
                e.getTempBlockDurationMinutes(), e.getAgentCommissionRate(),
                e.getUpdatedByAdminId(), e.getUpdatedAt()
        );
    }
}