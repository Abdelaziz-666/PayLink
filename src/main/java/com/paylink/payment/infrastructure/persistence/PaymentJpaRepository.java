package com.paylink.payment.infrastructure.persistence;

import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentJpaRepository extends JpaRepository<PaymentEntity, UUID> {

    Optional<PaymentEntity> findByPaymentReference(String paymentReference);

    Optional<PaymentEntity> findByIdempotencyKey(String idempotencyKey);

    List<PaymentEntity> findByStateAndNextRetryAtLessThanEqual(PaymentStatus state, Instant cutoff);

    List<PaymentEntity> findByBillerIdAndOccurredAtGreaterThanEqualAndOccurredAtLessThan(
            UUID billerId,
            Instant startInclusive,
            Instant endExclusive
    );

    List<PaymentEntity> findByBillerIdAndPaymentReferenceIn(
            UUID billerId,
            Collection<String> paymentReferences
    );

    List<PaymentEntity> findByBillerIdAndBillerTxRefIn(
            UUID billerId,
            Collection<String> billerTxRefs
    );

    long countByCustomerIdAndState(UUID customerId, PaymentStatus state);

    long countByCustomerIdAndStateAndChannelNot(
            UUID customerId,
            PaymentStatus state,
            PaymentChannel channel
    );

    @Query("""
            SELECT COALESCE(SUM(p.principalAmountEgp), 0)
            FROM PaymentEntity p
            WHERE p.customerId = :customerId
              AND p.occurredAt >= :dayStart
              AND p.state IN :activeStates
            """)
    BigDecimal sumCustomerPrincipalSince(
            @Param("customerId") UUID customerId,
            @Param("dayStart") Instant dayStart,
            @Param("activeStates") List<PaymentStatus> activeStates
    );
}