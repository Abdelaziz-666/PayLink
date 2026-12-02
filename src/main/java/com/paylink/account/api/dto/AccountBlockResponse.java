// 7. AccountBlockResponse.java
package com.paylink.account.api.dto;

import com.paylink.account.infrastructure.persistence.AccountBlockEntity;
import java.time.Instant;
import java.util.UUID;

public record AccountBlockResponse(
        UUID blockId,
        UUID userId,
        UUID blockedByUserId,
        String triggerType,
        String reason,
        String status,
        Instant blockedAt,
        Instant expiresAt,
        UUID unblockedByUserId,
        Instant unblockedAt
) {
    public static AccountBlockResponse from(AccountBlockEntity e) {
        return new AccountBlockResponse(
                e.getBlockId(), e.getUserId(), e.getBlockedByUserId(),
                e.getTriggerType(), e.getReason(), e.getStatus(),
                e.getBlockedAt(), e.getExpiresAt(), e.getUnblockedByUserId(), e.getUnblockedAt()
        );
    }
}