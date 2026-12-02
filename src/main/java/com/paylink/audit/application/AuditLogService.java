package com.paylink.audit.application;

import com.paylink.audit.domain.exception.InvalidAuditCommandException;
import com.paylink.audit.infrastructure.persistence.AuditLogEntity;
import com.paylink.audit.infrastructure.persistence.AuditLogJpaRepository;
import com.paylink.shared.ports.AuditLogPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AuditLogService implements AuditLogPort {

    private final AuditLogJpaRepository auditLogRepository;

    public AuditLogService(AuditLogJpaRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditCommand command) {
        validate(command);

        BigDecimal amountEgp = command.amount() != null ? command.amount().amount() : null;

        AuditLogEntity entity = new AuditLogEntity(
                command.actorUserId(),
                command.ledgerEntryId(),
                command.actorType(),
                command.actionType(),
                command.entityType(),
                command.entityId(),
                amountEgp,
                command.oldValue(),
                command.newValue(),
                command.reason(),
                Instant.now()
        );

        auditLogRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public List<AuditLogEntity> findEntityHistory(String entityType, UUID entityId) {
        return auditLogRepository.findByEntityTypeAndEntityIdOrderByCreatedAtAsc(entityType, entityId);
    }

    private void validate(AuditCommand command) {
        if (command == null) {
            throw new InvalidAuditCommandException("Audit command must not be null");
        }
        if (!"USER".equals(command.actorType()) && !"SYSTEM".equals(command.actorType())) {
            throw new InvalidAuditCommandException("Actor type must be USER or SYSTEM");
        }
        if ("USER".equals(command.actorType()) && command.actorUserId() == null) {
            throw new InvalidAuditCommandException("Actor user ID is required when actorType is USER");
        }
        if (command.actionType() == null || command.actionType().isBlank()) {
            throw new InvalidAuditCommandException("Action type is required");
        }
        if (command.entityType() == null || command.entityType().isBlank()) {
            throw new InvalidAuditCommandException("Entity type is required");
        }
        if (command.entityId() == null) {
            throw new InvalidAuditCommandException("Entity ID is required");
        }
        if (command.reason() == null || command.reason().isBlank()) {
            throw new InvalidAuditCommandException("Audit reason is required");
        }
    }
}