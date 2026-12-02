package com.paylink.payment.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PaymentStateHistoryJpaRepository extends JpaRepository<PaymentStateHistoryEntity, UUID> {

    List<PaymentStateHistoryEntity> findByPaymentIdOrderByChangedAtAsc(UUID paymentId);
}