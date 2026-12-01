package com.paylink.account.infrastructure.persistence;

import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SystemLimitConfigJpaRepository extends JpaRepository<SystemLimitConfigEntity, UUID> {
    Optional<SystemLimitConfigEntity> findByTier(VerificationLevel tier);
}
