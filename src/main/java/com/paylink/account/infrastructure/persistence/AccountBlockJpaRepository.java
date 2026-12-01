package com.paylink.account.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AccountBlockJpaRepository extends JpaRepository<AccountBlockEntity, UUID> {
    List<AccountBlockEntity> findByUserIdAndStatus(UUID userId, String status);
    List<AccountBlockEntity> findByUserIdOrderByBlockedAtDesc(UUID userId);
}
