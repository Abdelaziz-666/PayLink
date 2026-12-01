package com.paylink.account.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AgentProfileJpaRepository extends JpaRepository<AgentProfileEntity, UUID> {
    Optional<AgentProfileEntity> findByTerminalCode(String terminalCode);
    boolean existsByTerminalCode(String terminalCode);
}
