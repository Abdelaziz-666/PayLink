package com.paylink.payment.infrastructure.persistence;

import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentJpaRepository extends JpaRepository<PaymentEntity, UUID> {

    Optional<PaymentEntity> findByPaymentReference(String paymentReference);

    Optional<PaymentEntity> findByIdempotencyKey(String idempotencyKey);

    List<PaymentEntity> findByStateAndNextRetryAtLessThanEqual(PaymentStatus state, Instant cutoff);

    long countByCustomerIdAndState(UUID customerId, PaymentStatus state);

    long countByCustomerIdAndStateAndChannelNot(
            UUID customerId,
            PaymentStatus state,
            com.paylink.shared.domain.enums.SharedEnums.PaymentChannel channel
    );
}