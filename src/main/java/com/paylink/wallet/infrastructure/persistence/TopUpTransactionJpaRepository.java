package com.paylink.wallet.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TopUpTransactionJpaRepository extends JpaRepository<TopUpTransactionEntity, UUID> {
    Optional<TopUpTransactionEntity> findByExternalReference(String externalReference);
}
