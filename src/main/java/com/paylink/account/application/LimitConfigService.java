package com.paylink.account.application;

import com.paylink.account.domain.model.CustomerProfile;
import com.paylink.account.domain.service.VerificationUpgradePolicy;
import com.paylink.account.infrastructure.persistence.*;
import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import org.springframework.beans.factory.ObjectProvider;
import com.paylink.shared.domain.event.DomainEvent.AccountUpgradedEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class LimitConfigService {

    private final SystemLimitConfigJpaRepository limitConfigRepository;
    private final CustomerProfileJpaRepository customerProfileRepository;
    private final ObjectProvider<AuditLogPort> auditLogPortProvider;
    private final VerificationUpgradePolicy upgradePolicy = new VerificationUpgradePolicy();
    private ApplicationEventPublisher eventPublisher;

    @Autowired(required = false)
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public LimitConfigService(SystemLimitConfigJpaRepository limitConfigRepository, CustomerProfileJpaRepository customerProfileRepository, ObjectProvider<AuditLogPort> auditLogPortProvider) {
        this.limitConfigRepository = limitConfigRepository;
        this.customerProfileRepository = customerProfileRepository;
        this.auditLogPortProvider = auditLogPortProvider;
    }

    @Transactional(readOnly = true)
    public SystemLimitConfigEntity getConfigByTier(VerificationLevel tier) {
        return limitConfigRepository.findByTier(tier).orElseThrow(() -> new IllegalArgumentException("Limit config not found for tier: " + tier));
    }

    @Transactional(readOnly = true)
    public List<SystemLimitConfigEntity> getAllConfigs() {
        return limitConfigRepository.findAll();
    }

    @Transactional
    public SystemLimitConfigEntity updateTierLimits(VerificationLevel tier, UUID adminUserId, BigDecimal minPaymentAmountEgp, BigDecimal maxSinglePaymentEgp, BigDecimal dailyPaymentLimitEgp, int velocityMaxAttempts, int velocityWindowSeconds, int tempBlockDurationMinutes, BigDecimal agentCommissionRate) {
        if (minPaymentAmountEgp == null || minPaymentAmountEgp.compareTo(BigDecimal.ZERO) <= 0) throw new IllegalArgumentException("minPaymentAmountEgp must be positive");
        if (maxSinglePaymentEgp == null || maxSinglePaymentEgp.compareTo(minPaymentAmountEgp) < 0) throw new IllegalArgumentException("maxSinglePaymentEgp must be >= minPaymentAmountEgp");
        if (dailyPaymentLimitEgp == null || dailyPaymentLimitEgp.compareTo(BigDecimal.ZERO) <= 0) throw new IllegalArgumentException("dailyPaymentLimitEgp must be positive");
        if (velocityMaxAttempts <= 0 || velocityWindowSeconds <= 0 || tempBlockDurationMinutes <= 0) throw new IllegalArgumentException("Velocity and block durations must be positive");
        if (agentCommissionRate == null || agentCommissionRate.compareTo(BigDecimal.ZERO) < 0 || agentCommissionRate.compareTo(BigDecimal.ONE) > 0) throw new IllegalArgumentException("agentCommissionRate must be between 0 and 1");

        SystemLimitConfigEntity config = limitConfigRepository.findByTier(tier).orElseThrow(() -> new IllegalArgumentException("Limit config not found for tier: " + tier));
        BigDecimal oldDailyLimit = config.getDailyPaymentLimitEgp();

        config.setMinPaymentAmountEgp(minPaymentAmountEgp);
        config.setMaxSinglePaymentEgp(maxSinglePaymentEgp);
        config.setDailyPaymentLimitEgp(dailyPaymentLimitEgp);
        config.setVelocityMaxAttempts(velocityMaxAttempts);
        config.setVelocityWindowSeconds(velocityWindowSeconds);
        config.setTempBlockDurationMinutes(tempBlockDurationMinutes);
        config.setAgentCommissionRate(agentCommissionRate);
        config.setUpdatedByAdminId(adminUserId);
        config.setUpdatedAt(Instant.now());

        SystemLimitConfigEntity saved = limitConfigRepository.save(config);
        AuditLogPort auditLogPort = auditLogPortProvider.getIfAvailable();
        if (auditLogPort != null) {
            auditLogPort.record(new AuditCommand(adminUserId, null, "USER", "SYSTEM_LIMIT_CONFIG_UPDATED", "SYSTEM_LIMIT_CONFIG", config.getConfigId(), null, Map.of("tier", tier.name(), "dailyPaymentLimitEgp", oldDailyLimit), Map.of("tier", tier.name(), "dailyPaymentLimitEgp", dailyPaymentLimitEgp), "Admin limit configuration update"));
        }
        return saved;
    }

    @Transactional
    public CustomerProfileEntity recordLimitBreachAndEvaluateUpgrade(UUID customerId) {
        CustomerProfileEntity profileEntity = customerProfileRepository.findByIdForUpdate(customerId).orElseThrow(() -> new IllegalArgumentException("Customer profile not found: " + customerId));
        BigDecimal verifiedDailyLimit = limitConfigRepository.findByTier(VerificationLevel.VERIFIED).map(SystemLimitConfigEntity::getDailyPaymentLimitEgp).orElse(new BigDecimal("30000.00"));
        CustomerProfile domainProfile = new CustomerProfile(profileEntity.getCustomerId(), profileEntity.getVerificationLevel(), Money.ofEgp(profileEntity.getDailyLimitEgp()), profileEntity.getLimitExceededCount(), profileEntity.getVerifiedAt());

        domainProfile.recordLimitExceeded();
        boolean upgraded = upgradePolicy.evaluateAndApply(domainProfile, 0L, false, Money.ofEgp(verifiedDailyLimit), Instant.now());
        profileEntity.setLimitExceededCount(domainProfile.getLimitExceededCount());
        if (upgraded) {
            profileEntity.setVerificationLevel(domainProfile.getVerificationLevel());
            profileEntity.setDailyLimitEgp(domainProfile.getDailyLimit().amount());
            profileEntity.setVerifiedAt(domainProfile.getVerifiedAt());
            AuditLogPort auditLogPort = auditLogPortProvider.getIfAvailable();
            if (auditLogPort != null) {
                auditLogPort.record(new AuditCommand(
                        null,
                        null,
                        "SYSTEM",
                        "CUSTOMER_VERIFICATION_UPGRADED",
                        "CUSTOMER_PROFILE",
                        customerId,
                        null,
                        Map.of("verificationLevel", "BASIC", "limitExceededCount", domainProfile.getLimitExceededCount()),
                        Map.of("verificationLevel", "VERIFIED", "dailyLimitEgp", verifiedDailyLimit),
                        "Automatic upgrade after exceeding daily limit more than 5 times"
                ));
            }
        }
        CustomerProfileEntity saved = customerProfileRepository.save(profileEntity);
        if (upgraded && eventPublisher != null) { eventPublisher.publishEvent(new AccountUpgradedEvent(customerId, "VERIFIED", Money.ofEgp(verifiedDailyLimit), "Automatic upgrade after exceeding daily limit more than 5 times", Instant.now())); }
        return saved;
    }
}