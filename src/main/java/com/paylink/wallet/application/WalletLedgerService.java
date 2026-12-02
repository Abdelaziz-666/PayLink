package com.paylink.wallet.application;

import com.paylink.shared.domain.enums.SharedEnums.LedgerEntryType;
import com.paylink.shared.domain.enums.SharedEnums.WalletType;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import com.paylink.shared.ports.WalletOperationsPort;
import com.paylink.shared.ports.WalletProvisioningPort;
import com.paylink.wallet.domain.enums.WalletStatus;
import com.paylink.wallet.domain.model.Hold;
import com.paylink.wallet.domain.model.LedgerEntry;
import com.paylink.wallet.domain.model.Wallet;
import com.paylink.wallet.domain.service.LedgerBalanceCalculator;
import com.paylink.wallet.infrastructure.persistence.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class WalletLedgerService implements WalletOperationsPort, WalletProvisioningPort {

    public record WalletSummary(UUID walletId, UUID userId, WalletType walletType, String currency, BigDecimal totalBalanceEgp, BigDecimal heldBalanceEgp, BigDecimal availableBalanceEgp, WalletStatus status) {}

    private final WalletJpaRepository walletRepository;
    private final HoldJpaRepository holdRepository;
    private final LedgerEntryJpaRepository ledgerEntryRepository;
    private final ObjectProvider<AuditLogPort> auditLogPortProvider;
    private final LedgerBalanceCalculator balanceCalculator = new LedgerBalanceCalculator();

    public WalletLedgerService(
            WalletJpaRepository walletRepository,
            HoldJpaRepository holdRepository,
            LedgerEntryJpaRepository ledgerEntryRepository,
            ObjectProvider<AuditLogPort> auditLogPortProvider
    ) {
        this.walletRepository = walletRepository;
        this.holdRepository = holdRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.auditLogPortProvider = auditLogPortProvider;
    }

    @Override
    @Transactional
    public UUID createWallet(UUID userId, WalletType walletType) {
        Objects.requireNonNull(userId, "userId cannot be null");
        Objects.requireNonNull(walletType, "walletType cannot be null");
        if (walletRepository.findByUserIdAndWalletType(userId, walletType).isPresent()) {
            throw new IllegalStateException("Wallet of type " + walletType + " already exists for user: " + userId);
        }

        Wallet wallet = Wallet.createNew(UUID.randomUUID(), userId, walletType);
        WalletEntity entity = new WalletEntity(
                wallet.getWalletId(),
                wallet.getUserId(),
                wallet.getWalletType(),
                wallet.getCurrency(),
                wallet.getTotalBalance().amount(),
                wallet.getHeldBalance().amount(),
                wallet.getStatus(),
                wallet.getCreatedAt()
        );
        walletRepository.save(entity);
        recordAudit(null, "WALLET_CREATED", "WALLET", wallet.getWalletId(), null, null,
                Map.of("userId", userId.toString(), "walletType", walletType.name()),
                "Provisioned wallet on user registration");
        return wallet.getWalletId();
    }

    @Override
    @Transactional(readOnly = true)
    public UUID getActiveCustomerWalletId(UUID customerId) {
        WalletEntity wallet = walletRepository.findByUserIdAndWalletType(customerId, WalletType.CUSTOMER).orElseThrow(() -> new IllegalArgumentException("Customer wallet not found for user: " + customerId));
        if (wallet.getStatus() != WalletStatus.ACTIVE) throw new IllegalStateException("Customer wallet is not active: " + wallet.getWalletId());
        return wallet.getWalletId();
    }

    @Override
    @Transactional(readOnly = true)
    public UUID getActiveAgentFloatWalletId(UUID agentId) {
        WalletEntity wallet = walletRepository.findByUserIdAndWalletType(agentId, WalletType.AGENT_FLOAT).orElseThrow(() -> new IllegalArgumentException("Agent float wallet not found for agent: " + agentId));
        if (wallet.getStatus() != WalletStatus.ACTIVE) throw new IllegalStateException("Agent float wallet is not active: " + wallet.getWalletId());
        return wallet.getWalletId();
    }

    @Override
    @Transactional
    public UUID placeHold(UUID walletId, Money totalAmount, String paymentReference, String idempotencyKey) {
        Objects.requireNonNull(walletId, "walletId cannot be null");
        Objects.requireNonNull(totalAmount, "totalAmount cannot be null");
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<LedgerEntryEntity> existingEntry = ledgerEntryRepository.findByIdempotencyKey(idempotencyKey);
            if (existingEntry.isPresent()) throw new IllegalStateException("Hold already placed for idempotencyKey: " + idempotencyKey);
        }

        WalletEntity walletEntity = walletRepository.findByIdForUpdate(walletId).orElseThrow(() -> new IllegalArgumentException("Wallet not found: " + walletId));
        Wallet domainWallet = toDomainWallet(walletEntity);
        Instant now = Instant.now();
        Wallet.HoldPlacement placement = domainWallet.placeHold(totalAmount, paymentReference, idempotencyKey, now);

        walletEntity.setHeldBalanceEgp(domainWallet.getHeldBalance().amount());
        walletRepository.save(walletEntity);
        Hold hold = placement.hold();
        holdRepository.save(new HoldEntity(hold.getHoldId(), hold.getWalletId(), hold.getAmount().amount(), hold.getStatus(), hold.getPlacedAt()));
        LedgerEntryEntity savedLedger = ledgerEntryRepository.save(toLedgerEntryEntity(placement.ledgerEntry()));

        recordAudit(savedLedger.getEntryId(), "HOLD_PLACED", "HOLD", hold.getHoldId(), totalAmount,
                null, Map.of("walletId", walletId.toString(), "reference", paymentReference),
                "Hold placed for payment " + paymentReference);
        return hold.getHoldId();
    }

    @Override
    @Transactional
    public void captureHold(UUID holdId, UUID paymentId, Money principalAmount, Money feeAmount, UUID agentId, Money commissionAmount, String paymentReference) {
        Objects.requireNonNull(holdId, "holdId cannot be null");
        Objects.requireNonNull(paymentId, "paymentId cannot be null");

        HoldEntity holdEntity = holdRepository.findByIdForUpdate(holdId).orElseThrow(() -> new IllegalArgumentException("Hold not found: " + holdId));
        WalletEntity fundingWalletEntity = walletRepository.findByIdForUpdate(holdEntity.getWalletId()).orElseThrow(() -> new IllegalArgumentException("Wallet not found: " + holdEntity.getWalletId()));

        Wallet domainWallet = toDomainWallet(fundingWalletEntity);
        Hold domainHold = new Hold(holdEntity.getHoldId(), holdEntity.getWalletId(), Money.ofEgp(holdEntity.getAmountEgp()), holdEntity.getStatus(), holdEntity.getPlacedAt());

        Instant now = Instant.now();
        LedgerEntry debitEntry = domainWallet.captureHold(domainHold, paymentId, paymentReference, now);

        holdEntity.setStatus(domainHold.getStatus());
        fundingWalletEntity.setHeldBalanceEgp(domainWallet.getHeldBalance().amount());
        fundingWalletEntity.setTotalBalanceEgp(domainWallet.getTotalBalance().amount());
        holdRepository.save(holdEntity);
        walletRepository.save(fundingWalletEntity);
        LedgerEntryEntity savedDebitLedger = ledgerEntryRepository.save(toLedgerEntryEntity(debitEntry));

        recordAudit(savedDebitLedger.getEntryId(), "HOLD_CAPTURED", "HOLD", holdId, domainHold.getAmount(),
                Map.of("status", "ACTIVE"), Map.of("status", "CAPTURED", "paymentId", paymentId.toString()),
                "Captured held funds for payment " + paymentReference);

        Money safeFee = feeAmount != null ? feeAmount : Money.zero();
        Money safeCommission = (agentId != null && commissionAmount != null && commissionAmount.isPositive()) ? commissionAmount : Money.zero();

        if (safeCommission.isPositive()) {
            WalletEntity agentCommissionWalletEntity = walletRepository.findByUserIdAndWalletTypeForUpdate(agentId, WalletType.AGENT_COMMISSION).orElseThrow(() -> new IllegalArgumentException("Agent commission wallet not found for agent: " + agentId));
            Wallet domainCommissionWallet = toDomainWallet(agentCommissionWalletEntity);
            LedgerEntry commissionCredit = domainCommissionWallet.credit(safeCommission, LedgerEntryType.COMMISSION_CREDIT, paymentReference, null, "Agent commission credited for payment " + paymentReference, paymentId, null, null, now);
            agentCommissionWalletEntity.setTotalBalanceEgp(domainCommissionWallet.getTotalBalance().amount());
            walletRepository.save(agentCommissionWalletEntity);
            ledgerEntryRepository.save(toLedgerEntryEntity(commissionCredit));
        }

        Money platformFee = safeFee.subtract(safeCommission);
        if (platformFee.isPositive()) {
            WalletEntity platformWalletEntity = walletRepository.findByWalletTypeForUpdate(WalletType.PLATFORM_REVENUE).orElseThrow(() -> new IllegalStateException("Platform revenue wallet not found"));
            Wallet domainPlatformWallet = toDomainWallet(platformWalletEntity);
            LedgerEntry feeCredit = domainPlatformWallet.credit(platformFee, LedgerEntryType.FEE_CREDIT, paymentReference, null, "Platform fee revenue for payment " + paymentReference, paymentId, null, null, now);
            platformWalletEntity.setTotalBalanceEgp(domainPlatformWallet.getTotalBalance().amount());
            walletRepository.save(platformWalletEntity);
            ledgerEntryRepository.save(toLedgerEntryEntity(feeCredit));
        }
    }

    @Override
    @Transactional
    public void releaseHold(UUID holdId, UUID paymentId, String paymentReference) {
        Objects.requireNonNull(holdId, "holdId cannot be null");
        HoldEntity holdEntity = holdRepository.findByIdForUpdate(holdId).orElseThrow(() -> new IllegalArgumentException("Hold not found: " + holdId));
        WalletEntity walletEntity = walletRepository.findByIdForUpdate(holdEntity.getWalletId()).orElseThrow(() -> new IllegalArgumentException("Wallet not found: " + holdEntity.getWalletId()));

        Wallet domainWallet = toDomainWallet(walletEntity);
        Hold domainHold = new Hold(holdEntity.getHoldId(), holdEntity.getWalletId(), Money.ofEgp(holdEntity.getAmountEgp()), holdEntity.getStatus(), holdEntity.getPlacedAt());

        Instant now = Instant.now();
        LedgerEntry releaseEntry = domainWallet.releaseHold(domainHold, paymentId, paymentReference, now);

        holdEntity.setStatus(domainHold.getStatus());
        walletEntity.setHeldBalanceEgp(domainWallet.getHeldBalance().amount());
        holdRepository.save(holdEntity);
        walletRepository.save(walletEntity);
        LedgerEntryEntity savedReleaseLedger = ledgerEntryRepository.save(toLedgerEntryEntity(releaseEntry));

        recordAudit(savedReleaseLedger.getEntryId(), "HOLD_RELEASED", "HOLD", holdId, domainHold.getAmount(),
                Map.of("status", "ACTIVE"), Map.of("status", "RELEASED", "paymentId", String.valueOf(paymentId)),
                "Released held funds for payment " + paymentReference);
    }

    @Transactional(readOnly = true)
    public WalletSummary getWalletSummary(UUID walletId) {
        return toWalletSummary(walletRepository.findById(walletId).orElseThrow(() -> new IllegalArgumentException("Wallet not found: " + walletId)));
    }

    @Transactional(readOnly = true)
    public List<WalletSummary> getUserWallets(UUID userId) {
        return walletRepository.findByUserId(userId).stream().map(this::toWalletSummary).toList();
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryEntity> getLedgerEntries(UUID walletId) {
        return ledgerEntryRepository.findByWalletIdOrderByOccurredAtDesc(walletId);
    }

    @Transactional(readOnly = true)
    public boolean verifyWalletMatchesLedger(UUID walletId) {
        WalletEntity entity = walletRepository.findById(walletId).orElseThrow(() -> new IllegalArgumentException("Wallet not found: " + walletId));
        Wallet domainWallet = toDomainWallet(entity);
        List<LedgerEntry> entries = ledgerEntryRepository.findByWalletIdOrderByOccurredAtAsc(walletId).stream().map(e -> new LedgerEntry(e.getEntryId(), e.getWalletId(), e.getPaymentId(), e.getTopUpId(), e.getRefundId(), e.getEntryType(), Money.ofEgp(e.getAmountEgp()), e.getReference(), e.getIdempotencyKey(), e.getDescription(), e.getOccurredAt())).toList();
        return balanceCalculator.matchesWallet(domainWallet, entries);
    }

    public Wallet toDomainWallet(WalletEntity entity) {
        return new Wallet(entity.getWalletId(), entity.getUserId(), entity.getWalletType(), entity.getCurrency(), Money.ofEgp(entity.getTotalBalanceEgp()), Money.ofEgp(entity.getHeldBalanceEgp()), entity.getStatus(), entity.getVersion(), entity.getCreatedAt());
    }

    public LedgerEntryEntity toLedgerEntryEntity(LedgerEntry entry) {
        return new LedgerEntryEntity(entry.entryId(), entry.walletId(), entry.paymentId(), entry.topUpId(), entry.refundId(), entry.entryType(), entry.amount().amount(), entry.reference(), entry.idempotencyKey(), entry.description(), entry.occurredAt());
    }

    private WalletSummary toWalletSummary(WalletEntity entity) {
        return new WalletSummary(entity.getWalletId(), entity.getUserId(), entity.getWalletType(), entity.getCurrency(), entity.getTotalBalanceEgp(), entity.getHeldBalanceEgp(), entity.getTotalBalanceEgp().subtract(entity.getHeldBalanceEgp()), entity.getStatus());
    }

    private void recordAudit(UUID ledgerEntryId, String actionType, String entityType, UUID entityId, Money amount, Map<String, Object> oldValue, Map<String, Object> newValue, String reason) {
        AuditLogPort auditLogPort = auditLogPortProvider.getIfAvailable();
        if (auditLogPort != null) {
            auditLogPort.record(new AuditCommand(null, ledgerEntryId, "SYSTEM", actionType, entityType, entityId, amount, oldValue, newValue, reason));
        }
    }
}