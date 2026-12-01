package com.paylink.wallet.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LedgerEntryJpaRepository extends JpaRepository<LedgerEntryEntity, UUID> {
    Optional<LedgerEntryEntity> findByIdempotencyKey(String idempotencyKey);
    List<LedgerEntryEntity> findByWalletIdOrderByOccurredAtDesc(UUID walletId);
    List<LedgerEntryEntity> findByWalletIdOrderByOccurredAtAsc(UUID walletId);
}
