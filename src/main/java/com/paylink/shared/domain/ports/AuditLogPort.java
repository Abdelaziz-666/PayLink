package com.paylink.shared.ports;

import com.paylink.shared.domain.vo.Money;
import java.util.Map;
import java.util.UUID;

public interface AuditLogPort {

    void record(AuditCommand command);

    record AuditCommand(
            UUID actorUserId,       // null if SYSTEM job
            UUID ledgerEntryId,     // null for non-financial actions
            String actorType,       // "USER" or "SYSTEM"
            String actionType,
            String entityType,
            UUID entityId,
            Money amount,           // nullable
            Map<String, Object> oldValue,
            Map<String, Object> newValue,
            String reason
    ) {}
}