package com.paylink.payment.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BillerInteractionJpaRepository extends JpaRepository<BillerInteractionEntity, UUID> {

    List<BillerInteractionEntity> findByPaymentIdOrderByAttemptNumberAsc(UUID paymentId);

    int countByPaymentId(UUID paymentId);
}