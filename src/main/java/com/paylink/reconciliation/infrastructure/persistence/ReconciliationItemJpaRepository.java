package com.paylink.reconciliation.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReconciliationItemJpaRepository extends JpaRepository<ReconciliationItemEntity, UUID> {

    List<ReconciliationItemEntity> findByReportIdOrderByExternalReferenceAsc(UUID reportId);
}
