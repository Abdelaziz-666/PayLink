package com.paylink.reconciliation.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ReconciliationReportJpaRepository extends JpaRepository<ReconciliationReportEntity, UUID> {

    List<ReconciliationReportEntity> findAllByOrderByGeneratedAtDesc();

    List<ReconciliationReportEntity> findByBillerIdOrderByGeneratedAtDesc(UUID billerId);

    List<ReconciliationReportEntity> findBySettlementDateOrderByGeneratedAtDesc(LocalDate settlementDate);

    List<ReconciliationReportEntity> findByBillerIdAndSettlementDateOrderByGeneratedAtDesc(
            UUID billerId,
            LocalDate settlementDate
    );
}
