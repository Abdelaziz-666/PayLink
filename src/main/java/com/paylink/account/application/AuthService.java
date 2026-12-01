package com.paylink.account.application;

import com.paylink.account.domain.enums.AccountStatus;
import com.paylink.account.domain.model.AgentProfile;
import com.paylink.account.domain.model.CustomerProfile;
import com.paylink.account.domain.model.User;
import com.paylink.account.domain.service.VerificationUpgradePolicy;
import com.paylink.account.infrastructure.persistence.*;
import com.paylink.shared.domain.enums.SharedEnums.UserRole;
import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import com.paylink.shared.domain.enums.SharedEnums.WalletType;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import com.paylink.wallet.domain.model.Wallet;
import com.paylink.wallet.infrastructure.persistence.WalletEntity;
import com.paylink.wallet.infrastructure.persistence.WalletJpaRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class AuthService {

    public record RegisteredCustomerResult(UUID userId, UUID walletId, UserRole role, VerificationLevel verificationLevel, BigDecimal dailyLimitEgp) {}
    public record RegisteredAgentResult(UUID userId, UUID floatWalletId, UUID commissionWalletId, String terminalCode) {}
    public record AuthenticatedUser(UUID userId, String firstName, String lastName, String email, String phoneNumber, UserRole role, AccountStatus accountStatus) {}
    public record CustomerAccountDetails(UUID userId, String firstName, String lastName, String phoneNumber, String email, AccountStatus accountStatus, VerificationLevel verificationLevel, BigDecimal dailyLimitEgp, int limitExceededCount, Instant verifiedAt) {}

    private final UserJpaRepository userRepository;
    private final CustomerProfileJpaRepository customerProfileRepository;
    private final AgentProfileJpaRepository agentProfileRepository;
    private final WalletJpaRepository walletRepository;
    private final SystemLimitConfigJpaRepository limitConfigRepository;
    private final ObjectProvider<AuditLogPort> auditLogPortProvider;
    private final VerificationUpgradePolicy upgradePolicy = new VerificationUpgradePolicy();

    public AuthService(UserJpaRepository userRepository, CustomerProfileJpaRepository customerProfileRepository, AgentProfileJpaRepository agentProfileRepository, WalletJpaRepository walletRepository, SystemLimitConfigJpaRepository limitConfigRepository, ObjectProvider<AuditLogPort> auditLogPortProvider) {
        this.userRepository = userRepository;
        this.customerProfileRepository = customerProfileRepository;
        this.agentProfileRepository = agentProfileRepository;
        this.walletRepository = walletRepository;
        this.limitConfigRepository = limitConfigRepository;
        this.auditLogPortProvider = auditLogPortProvider;
    }

    @Transactional
    public RegisteredCustomerResult registerCustomer(String firstName, String lastName, String phoneNumber, String email, String rawPassword) {
        validateRawPassword(rawPassword);
        String normalizedEmail = email.trim().toLowerCase();
        String normalizedPhone = phoneNumber.trim();
        if (userRepository.existsByEmail(normalizedEmail)) throw new IllegalArgumentException("Email is already registered");
        if (userRepository.existsByPhoneNumber(normalizedPhone)) throw new IllegalArgumentException("Phone number is already registered");

        Instant now = Instant.now();
        UUID userId = UUID.randomUUID();
        User domainUser = User.registerCustomer(userId, firstName, lastName, normalizedPhone, normalizedEmail, hashPassword(rawPassword), now);
        BigDecimal basicDailyLimit = limitConfigRepository.findByTier(VerificationLevel.BASIC).map(SystemLimitConfigEntity::getDailyPaymentLimitEgp).orElse(new BigDecimal("5000.00"));

        userRepository.save(new UserEntity(domainUser.getUserId(), domainUser.getFirstName(), domainUser.getLastName(), domainUser.getPhoneNumber(), domainUser.getEmail(), domainUser.getPasswordHash(), domainUser.getRole(), domainUser.getAccountStatus(), domainUser.getCreatedAt()));
        customerProfileRepository.save(new CustomerProfileEntity(userId, VerificationLevel.BASIC, basicDailyLimit, 0, null));

        Wallet wallet = Wallet.createNew(UUID.randomUUID(), userId, WalletType.CUSTOMER);
        WalletEntity walletEntity = toWalletEntity(wallet);
        walletRepository.save(walletEntity);
        recordAudit(userId, "USER_REGISTERED", "USER", userId, null, Map.of("role", "CUSTOMER"));

        return new RegisteredCustomerResult(userId, walletEntity.getWalletId(), UserRole.CUSTOMER, VerificationLevel.BASIC, basicDailyLimit);
    }
    @Transactional
    public RegisteredAgentResult registerAgent(String firstName, String lastName, String phoneNumber, String email, String rawPassword, String terminalCode) {
        validateRawPassword(rawPassword);
        String normalizedEmail = email.trim().toLowerCase();
        String normalizedPhone = phoneNumber.trim();
        String normalizedTerminal = terminalCode != null ? terminalCode.trim() : "";
        if (userRepository.existsByEmail(normalizedEmail)) throw new IllegalArgumentException("Email is already registered");
        if (userRepository.existsByPhoneNumber(normalizedPhone)) throw new IllegalArgumentException("Phone number is already registered");
        if (normalizedTerminal.isEmpty() || agentProfileRepository.existsByTerminalCode(normalizedTerminal)) throw new IllegalArgumentException("Terminal code is invalid or already assigned");

        Instant now = Instant.now();
        UUID agentId = UUID.randomUUID();
        User domainUser = new User(agentId, firstName, lastName, normalizedPhone, normalizedEmail, hashPassword(rawPassword), UserRole.AGENT, AccountStatus.ACTIVE, now);
        AgentProfile domainAgent = new AgentProfile(agentId, normalizedTerminal, true, now);

        userRepository.save(new UserEntity(domainUser.getUserId(), domainUser.getFirstName(), domainUser.getLastName(), domainUser.getPhoneNumber(), domainUser.getEmail(), domainUser.getPasswordHash(), domainUser.getRole(), domainUser.getAccountStatus(), domainUser.getCreatedAt()));
        agentProfileRepository.save(new AgentProfileEntity(domainAgent.getAgentId(), domainAgent.getTerminalCode(), domainAgent.isActive(), domainAgent.getRegisteredAt()));

        Wallet floatWallet = Wallet.createNew(UUID.randomUUID(), agentId, WalletType.AGENT_FLOAT);
        Wallet commissionWallet = Wallet.createNew(UUID.randomUUID(), agentId, WalletType.AGENT_COMMISSION);
        walletRepository.save(toWalletEntity(floatWallet));
        walletRepository.save(toWalletEntity(commissionWallet));
        recordAudit(agentId, "AGENT_REGISTERED", "USER", agentId, null, Map.of("terminalCode", normalizedTerminal));

        return new RegisteredAgentResult(agentId, floatWallet.getWalletId(), commissionWallet.getWalletId(), normalizedTerminal);
    }

    @Transactional(readOnly = true)
    public AuthenticatedUser authenticate(String emailOrPhone, String rawPassword) {
        Objects.requireNonNull(emailOrPhone, "emailOrPhone cannot be null");
        Objects.requireNonNull(rawPassword, "rawPassword cannot be null");
        String identifier = emailOrPhone.trim();
        UserEntity user = identifier.contains("@")
                ? userRepository.findByEmail(identifier.toLowerCase()).orElseThrow(() -> new IllegalArgumentException("Invalid credentials"))
                : userRepository.findByPhoneNumber(identifier).orElseThrow(() -> new IllegalArgumentException("Invalid credentials"));
        if (!user.getPasswordHash().equals(hashPassword(rawPassword))) throw new IllegalArgumentException("Invalid credentials");
        if (user.getAccountStatus() == AccountStatus.BLOCKED) throw new IllegalStateException("User account is blocked");
        return new AuthenticatedUser(user.getUserId(), user.getFirstName(), user.getLastName(), user.getEmail(), user.getPhoneNumber(), user.getRole(), user.getAccountStatus());
    }

    @Transactional(readOnly = true)
    public CustomerAccountDetails getCustomerAccount(UUID customerId) {
        UserEntity user = userRepository.findById(customerId).orElseThrow(() -> new IllegalArgumentException("Customer user not found: " + customerId));
        CustomerProfileEntity profile = customerProfileRepository.findById(customerId).orElseThrow(() -> new IllegalArgumentException("Customer profile not found: " + customerId));
        return new CustomerAccountDetails(user.getUserId(), user.getFirstName(), user.getLastName(), user.getPhoneNumber(), user.getEmail(), user.getAccountStatus(), profile.getVerificationLevel(), profile.getDailyLimitEgp(), profile.getLimitExceededCount(), profile.getVerifiedAt());
    }

    @Transactional
    public boolean evaluateVerificationUpgrade(UUID customerId, long completedPaymentsCount, boolean allCompletedViaMobileApp) {
        CustomerProfileEntity profileEntity = customerProfileRepository.findByIdForUpdate(customerId).orElseThrow(() -> new IllegalArgumentException("Customer profile not found: " + customerId));
        BigDecimal verifiedDailyLimit = limitConfigRepository.findByTier(VerificationLevel.VERIFIED).map(SystemLimitConfigEntity::getDailyPaymentLimitEgp).orElse(new BigDecimal("30000.00"));
        CustomerProfile domainProfile = new CustomerProfile(profileEntity.getCustomerId(), profileEntity.getVerificationLevel(), Money.ofEgp(profileEntity.getDailyLimitEgp()), profileEntity.getLimitExceededCount(), profileEntity.getVerifiedAt());
        boolean upgraded = upgradePolicy.evaluateAndApply(domainProfile, completedPaymentsCount, allCompletedViaMobileApp, Money.ofEgp(verifiedDailyLimit), Instant.now());
        if (upgraded) {
            profileEntity.setVerificationLevel(domainProfile.getVerificationLevel());
            profileEntity.setDailyLimitEgp(domainProfile.getDailyLimit().amount());
            profileEntity.setVerifiedAt(domainProfile.getVerifiedAt());
            customerProfileRepository.save(profileEntity);
            recordAudit(customerId, "CUSTOMER_VERIFICATION_UPGRADED", "CUSTOMER_PROFILE", customerId, Map.of("verificationLevel", "BASIC"), Map.of("verificationLevel", "VERIFIED", "dailyLimitEgp", verifiedDailyLimit));
        }
        return upgraded;
    }

    private WalletEntity toWalletEntity(Wallet wallet) {
        return new WalletEntity(wallet.getWalletId(), wallet.getUserId(), wallet.getWalletType(), wallet.getCurrency(), wallet.getTotalBalance().amount(), wallet.getHeldBalance().amount(), wallet.getStatus(), wallet.getCreatedAt());
    }

    private void validateRawPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < 6) throw new IllegalArgumentException("Password must be at least 6 characters");
    }

    public static String hashPassword(String rawPassword) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(rawPassword.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    private void recordAudit(UUID actorUserId, String actionType, String entityType, UUID entityId, Map<String, Object> oldValue, Map<String, Object> newValue) {
        AuditLogPort auditLogPort = auditLogPortProvider.getIfAvailable();
        if (auditLogPort != null) auditLogPort.record(new AuditCommand(actorUserId, null, "USER", actionType, entityType, entityId, null, oldValue, newValue, null));
    }
}