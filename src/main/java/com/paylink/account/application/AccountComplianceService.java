package com.paylink.account.application;

import com.paylink.account.infrastructure.persistence.*;
import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AccountCompliancePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AccountComplianceService implements AccountCompliancePort {

    private final AccountBlockService accountBlockService;
    private final LimitConfigService limitConfigService;
    private final AuthService authService;
    private final CustomerProfileJpaRepository customerProfileRepository;
    private final AgentProfileJpaRepository agentProfileRepository;

    public AccountComplianceService(
            AccountBlockService accountBlockService,
            LimitConfigService limitConfigService,
            AuthService authService,
            CustomerProfileJpaRepository customerProfileRepository,
            AgentProfileJpaRepository agentProfileRepository
    ) {
        this.accountBlockService = accountBlockService;
        this.limitConfigService = limitConfigService;
        this.authService = authService;
        this.customerProfileRepository = customerProfileRepository;
        this.agentProfileRepository = agentProfileRepository;
    }

    @Override
    @Transactional
    public boolean isUserBlocked(UUID userId) {
        return accountBlockService.isUserBlocked(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isAgentActive(UUID agentId) {
        return agentProfileRepository.findById(agentId)
                .map(AgentProfileEntity::isActive)
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerTierSnapshot getCustomerTierSnapshot(UUID customerId) {
        CustomerProfileEntity profile = customerProfileRepository.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Customer profile not found: " + customerId));
        SystemLimitConfigEntity config = limitConfigService.getConfigByTier(profile.getVerificationLevel());

        return new CustomerTierSnapshot(
                customerId,
                profile.getVerificationLevel(),
                Money.ofEgp(config.getMinPaymentAmountEgp()),
                Money.ofEgp(config.getMaxSinglePaymentEgp()),
                Money.ofEgp(profile.getDailyLimitEgp()),
                config.getVelocityMaxAttempts(),
                config.getVelocityWindowSeconds(),
                config.getTempBlockDurationMinutes(),
                config.getDailyLimitTimezone()
        );
    }

    @Override
    @Transactional
    public void applyTemporaryVelocityBlock(UUID userId, String reason) {
        VerificationLevel tier = customerProfileRepository.findById(userId)
                .map(CustomerProfileEntity::getVerificationLevel)
                .orElse(VerificationLevel.BASIC);
        SystemLimitConfigEntity config = limitConfigService.getConfigByTier(tier);
        accountBlockService.blockUser(userId, null, "VELOCITY_RULE", reason, config.getTempBlockDurationMinutes());
    }

    @Override
    @Transactional
    public boolean recordLimitBreachAndEvaluateUpgrade(UUID customerId) {
        CustomerProfileEntity updated = limitConfigService.recordLimitBreachAndEvaluateUpgrade(customerId);
        return updated.getVerificationLevel() == VerificationLevel.VERIFIED;
    }

    @Override
    @Transactional
    public boolean evaluateUpgradeAfterCompletedPayment(
            UUID customerId,
            long completedPaymentsCount,
            boolean allCompletedPaymentsViaMobileApp
    ) {
        return authService.evaluateVerificationUpgrade(
                customerId,
                completedPaymentsCount,
                allCompletedPaymentsViaMobileApp
        );
    }
}