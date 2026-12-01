package com.paylink.wallet.application;

import com.paylink.shared.domain.enums.SharedEnums.LedgerEntryType;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import com.paylink.wallet.domain.model.LedgerEntry;
import com.paylink.wallet.domain.model.Wallet;
import com.paylink.wallet.infrastructure.persistence.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class TopUpService {

    private final WalletJpaRepository walletRepository;
    private final TopUpTransactionJpaRepository topUpRepository;
    private final LedgerEntryJpaRepository ledgerEntryRepository;
    private final WalletLedgerService walletLedgerService;
    private final ObjectProvider<AuditLogPort> auditLogPortProvider;

    public TopUpService(WalletJpaRepository walletRepository, TopUpTransactionJpaRepository topUpRepository, LedgerEntryJpaRepository ledgerEntryRepository, WalletLedgerService walletLedgerService, ObjectProvider<AuditLogPort> auditLogPortProvider) {
        this.walletRepository = walletRepository;
        this.topUpRepository = topUpRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.walletLedgerService = walletLedgerService;
        this.auditLogPortProvider = auditLogPortProvider;
    }

    @Transactional
    public TopUpTransactionEntity topUpWallet(UUID walletId, UUID initiatedByUserId, String fundingChannel, Money amount, String externalReference) {
        Objects.requireNonNull(walletId, "walletId cannot be null");
        Objects.requireNonNull(initiatedByUserId, "initiatedByUserId cannot be null");
        Objects.requireNonNull(amount, "amount cannot be null");
        if (!amount.isPositive()) throw new IllegalArgumentException("Top-up amount must be greater than zero");
        if (externalReference == null || externalReference.isBlank()) throw new IllegalArgumentException("externalReference is required");
        if (!"BANK_CARD".equals(fundingChannel) && !"BANK_TRANSFER".equals(fundingChannel) && !"AGENT_CASH".equals(fundingChannel)) throw new IllegalArgumentException("Invalid fundingChannel: " + fundingChannel);

        String normalizedRef = externalReference.trim();
        Optional<TopUpTransactionEntity> existing = topUpRepository.findByExternalReference(normalizedRef);
        if (existing.isPresent()) return existing.get();

        WalletEntity walletEntity = walletRepository.findByIdForUpdate(walletId).orElseThrow(() -> new IllegalArgumentException("Wallet not found: " + walletId));
        Instant now = Instant.now();
        UUID topUpId = UUID.randomUUID();
        LedgerEntryType entryType = "AGENT_CASH".equals(fundingChannel) ? LedgerEntryType.TOPUP_AGENT_CASH : LedgerEntryType.TOPUP_CARD;

        Wallet domainWallet = walletLedgerService.toDomainWallet(walletEntity);
        LedgerEntry creditEntry = domainWallet.credit(amount, entryType, normalizedRef, "topup-" + normalizedRef, "Wallet top-up via " + fundingChannel + " (" + normalizedRef + ")", null, topUpId, null, now);

        TopUpTransactionEntity topUpEntity = new TopUpTransactionEntity(topUpId, walletId, initiatedByUserId, fundingChannel, amount.amount(), normalizedRef, "COMPLETED", now);
        topUpRepository.save(topUpEntity);

        walletEntity.setTotalBalanceEgp(domainWallet.getTotalBalance().amount());
        walletRepository.save(walletEntity);
        LedgerEntryEntity savedLedger = ledgerEntryRepository.save(walletLedgerService.toLedgerEntryEntity(creditEntry));

        AuditLogPort auditLogPort = auditLogPortProvider.getIfAvailable();
        if (auditLogPort != null) {
            auditLogPort.record(new AuditCommand(initiatedByUserId, savedLedger.getEntryId(), "USER", "WALLET_TOPUP_COMPLETED", "WALLET", walletId, amount, null, Map.of("fundingChannel", fundingChannel, "externalReference", normalizedRef), "Wallet top-up"));
        }
        return topUpEntity;
    }
}