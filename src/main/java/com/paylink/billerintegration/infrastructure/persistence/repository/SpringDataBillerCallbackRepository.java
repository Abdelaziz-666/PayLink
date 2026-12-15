package com.paylink.billerintegration.infrastructure.persistence.repository;

import com.paylink.billerintegration.infrastructure.persistence.entity.BillerCallbackEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface SpringDataBillerCallbackRepository extends JpaRepository<BillerCallbackEntity, UUID> {
    boolean existsByExternalEventId(String externalEventId);
}