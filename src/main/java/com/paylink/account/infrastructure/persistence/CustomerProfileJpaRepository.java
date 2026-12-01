package com.paylink.account.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CustomerProfileJpaRepository extends JpaRepository<CustomerProfileEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CustomerProfileEntity c WHERE c.customerId = :customerId")
    Optional<CustomerProfileEntity> findByIdForUpdate(@Param("customerId") UUID customerId);
}
