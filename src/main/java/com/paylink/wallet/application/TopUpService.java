package com.paylink.wallet.application;

import com.paylink.shared.domain.enums.SharedEnums.LedgerEntryType;
import com.paylink.shared.domain.enums.SharedEnums.WalletType;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AccountCompliancePort;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import com.paylink.wallet.domain.model.LedgerEntry;
import com.paylink.wallet.domain.model.Wallet;
import com.paylink.wallet.infrastructure.persistence.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class TopUpService {

    public record CommissionSettlementResult(
            UUID settlementEntryId,
            UUID agentId,
            UUID commissionWalletId,
            BigDecimal settledAmountEgp,
            BigDecimal remainingCommissionBalanceEgp,
            String externalReference,
            Instant settledAt
    ) {}

    private final WalletJpaRepository walletRepository;
    private final TopUpTransactionJpaRepository topUpRepository;
    private final LedgerEntryJpaRepository ledgerEntryRepository;
    private final WalletLedgerService walletLedgerService;
    private final ObjectProvider<AccountCompliancePort> accountCompliancePortProvider;
    private final ObjectProvider<AuditLogPort> auditLogPortProvider;

    public TopUpService(
            WalletJpaRepository walletRepository,
            TopUpTransactionJpaRepository topUpRepository,
            LedgerEntryJpaRepository ledgerEntryRepository,
            WalletLedgerService walletLedgerService,
            ObjectProvider<AccountCompliancePort> accountCompliancePortProvider,
            ObjectProvider<AuditLogPort> auditLogPortProvider
    ) {
        this.walletRepository = walletRepository;
        this.topUpRepository = topUpRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.walletLedgerService = walletLedgerService;
        this.accountCompliancePortProvider = accountCompliancePortProvider;
        this.auditLogPortProvider = auditLogPortProvider;
    }

    @Transactional
    public TopUpTransactionEntity topUpWallet(UUID walletId, UUID initiatedByUserId, String fundingChannel, Money amount, String externalReference) {
        Objects.requireNonNull(walletId, "walletId cannot be null");
        Objects.requireNonNull(initiatedByUserId, "initiatedByUserId cannot be null");
        Objects.requireNonNull(amount, "amount cannot be null");
        if (!amount.isPositive()) throw new IllegalArgumentException("Top-up amount must be greater than zero");
        if (externalReference == null || externalReference.isBlank()) throw new IllegalArgumentException("externalReference is required");
        if (!"BANK_CARD".equals(fundingChannel) && !"BANK_TRANSFER".equals(fundingChannel) && !"AGENT_CASH".equals(fundingChannel)) {
            throw new IllegalArgumentException("Invalid fundingChannel: " + fundingChannel);
        }

        String normalizedRef = externalReference.trim();
        Optional<TopUpTransactionEntity> existing = topUpRepository.findByExternalReference(normalizedRef);
        if (existing.isPresent()) return existing.get();

        AccountCompliancePort compliancePort = accountCompliancePortProvider.getIfAvailable();
        if (compliancePort != null && compliancePort.isUserBlocked(initiatedByUserId)) {
            throw new IllegalStateException("Initiating user account is blocked");
        }

        if ("AGENT_CASH".equals(fundingChannel)) {
            return processAgentCashTopUp(walletId, initiatedByUserId, amount, normalizedRef, compliancePort);
        }

        WalletEntity walletEntity = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new IllegalArgumentException("Wallet not found: " + walletId));

        LedgerEntryType entryType;
        String actionType;
        if (walletEntity.getWalletType() == WalletType.AGENT_FLOAT) {
            entryType = LedgerEntryType.FLOAT_REPLENISHMENT_CREDIT;
            actionType = "AGENT_FLOAT_REPLENISHED";
        } else if (walletEntity.getWalletType() == WalletType.CUSTOMER) {
            entryType = LedgerEntryType.TOPUP_CARD;
            actionType = "WALLET_TOPUP_COMPLETED";
        } else {
            throw new IllegalArgumentException("Top-up is not supported for wallet type: " + walletEntity.getWalletType());
        }

        Instant now = Instant.now();
        UUID topUpId = UUID.randomUUID();
        Wallet domainWallet = walletLedgerService.toDomainWallet(walletEntity);
        LedgerEntry creditEntry = domainWallet.credit(
                amount, entryType, normalizedRef, "topup-" + normalizedRef,
                "Wallet top-up via " + fundingChannel + " (" + normalizedRef + ")",
                null, topUpId, null, now
        );

        TopUpTransactionEntity topUpEntity = new TopUpTransactionEntity(topUpId, walletId, initiatedByUserId, fundingChannel, amount.amount(), normalizedRef, "COMPLETED", now);
        topUpRepository.save(topUpEntity);

        walletEntity.setTotalBalanceEgp(domainWallet.getTotalBalance().amount());
        walletRepository.save(walletEntity);
        LedgerEntryEntity savedLedger = ledgerEntryRepository.save(walletLedgerService.toLedgerEntryEntity(creditEntry));

        recordAudit(initiatedByUserId, savedLedger.getEntryId(), actionType, walletId, amount,
                Map.of("fundingChannel", fundingChannel, "externalReference", normalizedRef),
                "Wallet top-up via " + fundingChannel);
        return topUpEntity;
    }

    @Transactional
    public TopUpTransactionEntity replenishAgentFloat(UUID agentId, UUID initiatedByUserId, String fundingChannel, Money amount, String externalReference) {
        Objects.requireNonNull(agentId, "agentId cannot be null");
        if (!"BANK_CARD".equals(fundingChannel) && !"BANK_TRANSFER".equals(fundingChannel)) {
            throw new IllegalArgumentException("Agent float replenishment requires BANK_CARD or BANK_TRANSFER");
        }
        WalletEntity floatWallet = walletRepository.findByUserIdAndWalletType(agentId, WalletType.AGENT_FLOAT)
                .orElseThrow(() -> new IllegalArgumentException("Agent float wallet not found for agent: " + agentId));
        return topUpWallet(floatWallet.getWalletId(), initiatedByUserId, fundingChannel, amount, externalReference);
    }

    @Transactional
    public CommissionSettlementResult settleAgentCommission(UUID agentId, UUID initiatedByUserId, Money amount, String externalReference) {
        Objects.requireNonNull(agentId, "agentId cannot be null");
        Objects.requireNonNull(initiatedByUserId, "initiatedByUserId cannot be null");
        Objects.requireNonNull(amount, "amount cannot be null");
        if (!amount.isPositive()) throw new IllegalArgumentException("Settlement amount must be greater than zero");
        if (externalReference == null || externalReference.isBlank()) throw new IllegalArgumentException("externalReference is required");

        AccountCompliancePort compliancePort = accountCompliancePortProvider.getIfAvailable();
        if (compliancePort != null && compliancePort.isUserBlocked(initiatedByUserId)) {
            throw new IllegalStateException("Initiating user account is blocked");
        }

        String normalizedRef = externalReference.trim();
        String idempotencyKey = "commission-settlement-" + normalizedRef;

        WalletEntity commissionEntity = walletRepository.findByUserIdAndWalletTypeForUpdate(agentId, WalletType.AGENT_COMMISSION)
                .orElseThrow(() -> new IllegalArgumentException("Agent commission wallet not found for agent: " + agentId));

        Optional<LedgerEntryEntity> existingEntry = ledgerEntryRepository.findByIdempotencyKey(idempotencyKey);
        if (existingEntry.isPresent()) {
            LedgerEntryEntity entry = existingEntry.get();
            return new CommissionSettlementResult(
                    entry.getEntryId(), agentId, commissionEntity.getWalletId(),
                    entry.getAmountEgp(), commissionEntity.getTotalBalanceEgp(), normalizedRef, entry.getOccurredAt()
            );
        }

        Instant now = Instant.now();
        Wallet domainCommissionWallet = walletLedgerService.toDomainWallet(commissionEntity);
        LedgerEntry debitEntry = domainCommissionWallet.debit(
                amount,
                LedgerEntryType.COMMISSION_SETTLEMENT_DEBIT,
                normalizedRef,
                idempotencyKey,
                "Agent commission settlement (" + normalizedRef + ")",
                null,
                null,
                null,
                now
        );

        commissionEntity.setTotalBalanceEgp(domainCommissionWallet.getTotalBalance().amount());
        walletRepository.save(commissionEntity);
        LedgerEntryEntity savedLedger = ledgerEntryRepository.save(walletLedgerService.toLedgerEntryEntity(debitEntry));

        recordAudit(initiatedByUserId, savedLedger.getEntryId(), "AGENT_COMMISSION_SETTLED", commissionEntity.getWalletId(), amount,
                Map.of("agentId", agentId.toString(), "externalReference", normalizedRef),
                "Agent commission settlement");

        return new CommissionSettlementResult(
                savedLedger.getEntryId(), agentId, commissionEntity.getWalletId(),
                amount.amount(), commissionEntity.getTotalBalanceEgp(), normalizedRef, now
        );
    }

    private TopUpTransactionEntity processAgentCashTopUp(
            UUID customerWalletId,
            UUID agentId,
            Money amount,
            String normalizedRef,
            AccountCompliancePort compliancePort
    ) {
        if (compliancePort != null && !compliancePort.isAgentActive(agentId)) {
            throw new IllegalStateException("Agent is not active or not authorized for cash top-ups: " + agentId);
        }

        WalletEntity agentFloatLookup = walletRepository.findByUserIdAndWalletType(agentId, WalletType.AGENT_FLOAT)
                .orElseThrow(() -> new IllegalArgumentException("Agent float wallet not found for agent: " + agentId));
        UUID agentFloatWalletId = agentFloatLookup.getWalletId();

        if (agentFloatWalletId.equals(customerWalletId)) {
            throw new IllegalArgumentException("Agent cannot perform AGENT_CASH top-up into their own float wallet");
        }

        // Lock both wallets in deterministic UUID order to prevent deadlocks
        if (agentFloatWalletId.compareTo(customerWalletId) < 0) {
            walletRepository.findByIdForUpdate(agentFloatWalletId);
            walletRepository.findByIdForUpdate(customerWalletId);
        } else {
            walletRepository.findByIdForUpdate(customerWalletId);
            walletRepository.findByIdForUpdate(agentFloatWalletId);
        }

        WalletEntity agentFloatEntity = walletRepository.findByIdForUpdate(agentFloatWalletId)
                .orElseThrow(() -> new IllegalArgumentException("Agent float wallet not found: " + agentFloatWalletId));
        WalletEntity customerWalletEntity = walletRepository.findByIdForUpdate(customerWalletId)
                .orElseThrow(() -> new IllegalArgumentException("Customer wallet not found: " + customerWalletId));

        if (customerWalletEntity.getWalletType() != WalletType.CUSTOMER) {
            throw new IllegalArgumentException("AGENT_CASH top-up target must be a CUSTOMER wallet");
        }

        Instant now = Instant.now();
        UUID topUpId = UUID.randomUUID();

        Wallet domainAgentFloat = walletLedgerService.toDomainWallet(agentFloatEntity);
        Wallet domainCustomerWallet = walletLedgerService.toDomainWallet(customerWalletEntity);

        LedgerEntry floatDebitEntry = domainAgentFloat.debit(
                amount,
                LedgerEntryType.FLOAT_TOPUP_DEBIT,
                normalizedRef,
                "float-debit-" + normalizedRef,
                "Agent float debited for customer cash top-up (" + normalizedRef + ")",
                null,
                topUpId,
                null,
                now
        );

        LedgerEntry customerCreditEntry = domainCustomerWallet.credit(
                amount,
                LedgerEntryType.TOPUP_AGENT_CASH,
                normalizedRef,
                "topup-" + normalizedRef,
                "Wallet top-up via AGENT_CASH (" + normalizedRef + ")",
                null,
                topUpId,
                null,
                now
        );

        TopUpTransactionEntity topUpEntity = new TopUpTransactionEntity(
                topUpId, customerWalletId, agentId, "AGENT_CASH", amount.amount(), normalizedRef, "COMPLETED", now
        );
        topUpRepository.save(topUpEntity);

        agentFloatEntity.setTotalBalanceEgp(domainAgentFloat.getTotalBalance().amount());
        customerWalletEntity.setTotalBalanceEgp(domainCustomerWallet.getTotalBalance().amount());
        walletRepository.save(agentFloatEntity);
        walletRepository.save(customerWalletEntity);

        ledgerEntryRepository.save(walletLedgerService.toLedgerEntryEntity(floatDebitEntry));
        LedgerEntryEntity savedCustomerLedger = ledgerEntryRepository.save(walletLedgerService.toLedgerEntryEntity(customerCreditEntry));

        recordAudit(agentId, savedCustomerLedger.getEntryId(), "AGENT_CASH_TOPUP_COMPLETED", customerWalletId, amount,
                Map.of("agentId", agentId.toString(), "agentFloatWalletId", agentFloatWalletId.toString(), "externalReference", normalizedRef),
                "Customer cash top-up via agent");

        return topUpEntity;
    }

    private void recordAudit(UUID actorUserId, UUID ledgerEntryId, String actionType, UUID walletId, Money amount, Map<String, Object> newValue, String reason) {
        AuditLogPort auditLogPort = auditLogPortProvider.getIfAvailable();
        if (auditLogPort != null) {
            auditLogPort.record(new AuditCommand(actorUserId, ledgerEntryId, "USER", actionType, "WALLET", walletId, amount, null, newValue, reason));
        }
    }
}