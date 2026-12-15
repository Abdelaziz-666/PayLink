package com.paylink.billercatalog.infrastructure.persistence.repository;

import com.paylink.billercatalog.infrastructure.persistence.entity.ServiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataServiceRepository extends JpaRepository<ServiceEntity, UUID> {
    Optional<ServiceEntity> findByServiceCodeIgnoreCase(String serviceCode);
    List<ServiceEntity> findAllByBillerId(UUID billerId);
    List<ServiceEntity> findAllByBillerIdAndActiveTrue(UUID billerId);
    boolean existsByServiceCodeIgnoreCase(String serviceCode);
}