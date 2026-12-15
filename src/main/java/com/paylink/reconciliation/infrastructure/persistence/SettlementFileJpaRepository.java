package com.paylink.reconciliation.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SettlementFileJpaRepository extends JpaRepository<SettlementFileEntity, UUID> {

    boolean existsByFileName(String fileName);

    Optional<SettlementFileEntity> findByFileName(String fileName);
}
