package com.paylink.account.api;

import com.paylink.account.infrastructure.persistence.AccountBlockEntity;
import com.paylink.account.infrastructure.persistence.SystemLimitConfigEntity;
import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class AccountDtos {
    private AccountDtos() {}

    public record RegisterCustomerRequest(String firstName, String lastName, String phoneNumber, String email, String password) {}
    public record RegisterAgentRequest(String firstName, String lastName, String phoneNumber, String email, String password, String terminalCode) {}
    public record LoginRequest(String emailOrPhone, String password) {}
    public record EvaluateUpgradeRequest(long completedPaymentsCount, boolean allCompletedViaMobileApp) {}
    public record BlockUserRequest(UUID actorUserId, String triggerType, String reason, Integer durationMinutes) {}
    public record UnblockUserRequest(UUID supportUserId) {}

    public record UpdateTierLimitRequest(
            UUID adminUserId,
            BigDecimal minPaymentAmountEgp,
            BigDecimal maxSinglePaymentEgp,
            BigDecimal dailyPaymentLimitEgp,
            int velocityMaxAttempts,
            int velocityWindowSeconds,
            int tempBlockDurationMinutes,
            BigDecimal agentCommissionRate
    ) {}

    public record AccountBlockResponse(UUID blockId, UUID userId, UUID blockedByUserId, String triggerType, String reason, String status, Instant blockedAt, Instant expiresAt, UUID unblockedByUserId, Instant unblockedAt) {
        public static AccountBlockResponse from(AccountBlockEntity e) {
            return new AccountBlockResponse(e.getBlockId(), e.getUserId(), e.getBlockedByUserId(), e.getTriggerType(), e.getReason(), e.getStatus(), e.getBlockedAt(), e.getExpiresAt(), e.getUnblockedByUserId(), e.getUnblockedAt());
        }
    }

    public record LimitConfigResponse(UUID configId, VerificationLevel tier, BigDecimal minPaymentAmountEgp, BigDecimal maxSinglePaymentEgp, BigDecimal dailyPaymentLimitEgp, int velocityMaxAttempts, int velocityWindowSeconds, int tempBlockDurationMinutes, BigDecimal agentCommissionRate, UUID updatedByAdminId, Instant updatedAt) {
        public static LimitConfigResponse from(SystemLimitConfigEntity e) {
            return new LimitConfigResponse(e.getConfigId(), e.getTier(), e.getMinPaymentAmountEgp(), e.getMaxSinglePaymentEgp(), e.getDailyPaymentLimitEgp(), e.getVelocityMaxAttempts(), e.getVelocityWindowSeconds(), e.getTempBlockDurationMinutes(), e.getAgentCommissionRate(), e.getUpdatedByAdminId(), e.getUpdatedAt());
        }
    }
}