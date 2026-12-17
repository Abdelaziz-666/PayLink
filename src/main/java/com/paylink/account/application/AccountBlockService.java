package com.paylink.account.application;

import com.paylink.account.domain.enums.AccountStatus;
import com.paylink.account.domain.model.User;
import com.paylink.account.infrastructure.persistence.*;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import org.springframework.beans.factory.ObjectProvider;
import com.paylink.shared.domain.event.DomainEvent.AccountBlockStatusChangedEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class AccountBlockService {

    private final UserJpaRepository userRepository;
    private final AccountBlockJpaRepository blockRepository;
    private final ObjectProvider<AuditLogPort> auditLogPortProvider;
    private ApplicationEventPublisher eventPublisher;

    @Autowired(required = false)
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public AccountBlockService(UserJpaRepository userRepository, AccountBlockJpaRepository blockRepository, ObjectProvider<AuditLogPort> auditLogPortProvider) {
        this.userRepository = userRepository;
        this.blockRepository = blockRepository;
        this.auditLogPortProvider = auditLogPortProvider;
    }

    @Transactional
    public AccountBlockEntity blockUser(UUID targetUserId, UUID actorUserId, String triggerType, String reason, Integer durationMinutes) {
        Objects.requireNonNull(targetUserId, "targetUserId cannot be null");
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Block reason is required");
        if (!"VELOCITY_RULE".equals(triggerType) && !"MANUAL_SUPPORT".equals(triggerType)) throw new IllegalArgumentException("Invalid triggerType: " + triggerType);

        UserEntity userEntity = userRepository.findById(targetUserId).orElseThrow(() -> new IllegalArgumentException("User not found: " + targetUserId));
        User domainUser = toDomainUser(userEntity);
        domainUser.block();
        userEntity.setAccountStatus(domainUser.getAccountStatus());
        userRepository.save(userEntity);

        Instant now = Instant.now();
        Instant expiresAt = (durationMinutes != null && durationMinutes > 0) ? now.plus(durationMinutes, ChronoUnit.MINUTES) : null;
        AccountBlockEntity saved = blockRepository.save(new AccountBlockEntity(UUID.randomUUID(), targetUserId, actorUserId, triggerType, reason.trim(), "ACTIVE", now, expiresAt));

        AuditLogPort auditLogPort = auditLogPortProvider.getIfAvailable();
        if (auditLogPort != null) {
            auditLogPort.record(new AuditCommand(actorUserId, null, actorUserId != null ? "USER" : "SYSTEM", "ACCOUNT_BLOCKED", "USER", targetUserId, null, Map.of("accountStatus", "ACTIVE"), Map.of("accountStatus", "BLOCKED", "triggerType", triggerType), reason.trim()));
        }
        if (eventPublisher != null) { eventPublisher.publishEvent(new AccountBlockStatusChangedEvent(targetUserId, true, triggerType, reason.trim(), now)); }
        return saved;
    }

    @Transactional
    public void unblockUser(UUID targetUserId, UUID supportUserId) {
        Objects.requireNonNull(targetUserId, "targetUserId cannot be null");
        Objects.requireNonNull(supportUserId, "supportUserId cannot be null");

        UserEntity userEntity = userRepository.findById(targetUserId).orElseThrow(() -> new IllegalArgumentException("User not found: " + targetUserId));
        User domainUser = toDomainUser(userEntity);
        domainUser.unblock();
        userEntity.setAccountStatus(domainUser.getAccountStatus());
        userRepository.save(userEntity);

        Instant now = Instant.now();
        List<AccountBlockEntity> activeBlocks = blockRepository.findByUserIdAndStatus(targetUserId, "ACTIVE");
        for (AccountBlockEntity block : activeBlocks) {
            block.setStatus("UNBLOCKED");
            block.setUnblockedByUserId(supportUserId);
            block.setUnblockedAt(now);
        }
        blockRepository.saveAll(activeBlocks);

        AuditLogPort auditLogPort = auditLogPortProvider.getIfAvailable();
        if (auditLogPort != null) {
            auditLogPort.record(new AuditCommand(supportUserId, null, "USER", "ACCOUNT_UNBLOCKED", "USER", targetUserId, null, Map.of("accountStatus", "BLOCKED"), Map.of("accountStatus", "ACTIVE"), "Unblocked by support"));
        }
        if (eventPublisher != null) { eventPublisher.publishEvent(new AccountBlockStatusChangedEvent(targetUserId, false, "MANUAL_SUPPORT", "Unblocked by support", now)); }
    }

    @Transactional
    public boolean isUserBlocked(UUID userId) {
        UserEntity userEntity = userRepository.findById(userId).orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));
        if (userEntity.getAccountStatus() != AccountStatus.BLOCKED) return false;

        Instant now = Instant.now();
        List<AccountBlockEntity> activeBlocks = blockRepository.findByUserIdAndStatus(userId, "ACTIVE");
        boolean hasValidBlock = false;
        for (AccountBlockEntity block : activeBlocks) {
            if (block.getExpiresAt() != null && !block.getExpiresAt().isAfter(now)) {
                block.setStatus("UNBLOCKED");
                block.setUnblockedAt(now);
                blockRepository.save(block);
            } else {
                hasValidBlock = true;
            }
        }
        if (!hasValidBlock) {
            userEntity.setAccountStatus(AccountStatus.ACTIVE);
            userRepository.save(userEntity);
            return false;
        }
        return true;
    }

    @Transactional(readOnly = true)
    public List<AccountBlockEntity> getBlockHistory(UUID userId) {
        return blockRepository.findByUserIdOrderByBlockedAtDesc(userId);
    }

    private User toDomainUser(UserEntity entity) {
        return new User(entity.getUserId(), entity.getFirstName(), entity.getLastName(), entity.getPhoneNumber(), entity.getEmail(), entity.getPasswordHash(), entity.getRole(), entity.getAccountStatus(), entity.getCreatedAt());
    }
}