package com.paylink.unit.audit;

import com.paylink.audit.application.AuditLogService;


import com.paylink.audit.domain.exception.InvalidAuditCommandException;
import com.paylink.audit.infrastructure.persistence.AuditLogEntity;
import com.paylink.audit.infrastructure.persistence.AuditLogJpaRepository;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class AuditLogServiceTest {

    private AuditLogJpaRepository auditLogRepository;
    private AuditLogService auditLogService;

    @BeforeEach
    void setUp() {
        auditLogRepository = mock(AuditLogJpaRepository.class);
        auditLogService = new AuditLogService(auditLogRepository);
    }

    @Test
    void shouldPersistUserFinancialAuditRecordWithOldAndNewValues() {
        UUID userId = UUID.randomUUID();
        UUID ledgerId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();

        AuditCommand command = new AuditCommand(
                userId,
                ledgerId,
                "USER",
                "HOLD_PLACED",
                "PAYMENT",
                paymentId,
                new Money(new BigDecimal("352.50"), "EGP"),
                Map.of("state", "INITIATED"),
                Map.of("state", "FUNDS_HELD"),
                "Funds reserved before biller dispatch"
        );

        auditLogService.record(command);

        ArgumentCaptor<AuditLogEntity> captor = ArgumentCaptor.forClass(AuditLogEntity.class);
        verify(auditLogRepository).save(captor.capture());

        AuditLogEntity saved = captor.getValue();
        assertEquals(userId, saved.getActorUserId());
        assertEquals(ledgerId, saved.getLedgerEntryId());
        assertEquals("USER", saved.getActorType());
        assertEquals("HOLD_PLACED", saved.getActionType());
        assertEquals("PAYMENT", saved.getEntityType());
        assertEquals(paymentId, saved.getEntityId());
        assertEquals(new BigDecimal("352.50"), saved.getAmountEgp());
        assertEquals("INITIATED", saved.getOldValue().get("state"));
        assertEquals("FUNDS_HELD", saved.getNewValue().get("state"));
        assertEquals("Funds reserved before biller dispatch", saved.getReason());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void shouldAllowSystemActorWithoutUserIdOrLedgerId() {
        UUID paymentId = UUID.randomUUID();

        AuditCommand command = new AuditCommand(
                null,
                null,
                "SYSTEM",
                "UNKNOWN_REQUERY_TIMEOUT",
                "PAYMENT",
                paymentId,
                null,
                Map.of("retryCount", 0),
                Map.of("retryCount", 1),
                "Scheduled requery attempt 1 timed out"
        );

        auditLogService.record(command);

        ArgumentCaptor<AuditLogEntity> captor = ArgumentCaptor.forClass(AuditLogEntity.class);
        verify(auditLogRepository).save(captor.capture());
        assertNull(captor.getValue().getActorUserId());
        assertNull(captor.getValue().getLedgerEntryId());
    }

    @Test
    void shouldRejectUserActorWhenActorUserIdIsMissing() {
        AuditCommand command = new AuditCommand(
                null,
                null,
                "USER",
                "HOLD_PLACED",
                "PAYMENT",
                UUID.randomUUID(),
                null,
                null,
                null,
                "Funds reserved"
        );

        assertThrows(InvalidAuditCommandException.class, () -> auditLogService.record(command));
        verifyNoInteractions(auditLogRepository);
    }

    @Test
    void shouldRejectAuditCommandWithBlankReason() {
        AuditCommand command = new AuditCommand(
                UUID.randomUUID(),
                null,
                "USER",
                "HOLD_PLACED",
                "PAYMENT",
                UUID.randomUUID(),
                null,
                null,
                null,
                "   "
        );

        assertThrows(InvalidAuditCommandException.class, () -> auditLogService.record(command));
        verifyNoInteractions(auditLogRepository);
    }
}