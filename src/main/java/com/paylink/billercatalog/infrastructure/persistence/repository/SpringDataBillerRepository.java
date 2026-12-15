package com.paylink.billercatalog.infrastructure.persistence.repository;

import com.paylink.billercatalog.infrastructure.persistence.entity.BillerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataBillerRepository extends JpaRepository<BillerEntity, UUID> {
    Optional<BillerEntity> findByBillerCodeIgnoreCase(String billerCode);
    List<BillerEntity> findAllByActiveTrue();
    boolean existsByBillerCodeIgnoreCase(String billerCode);
}