package com.paylink.wallet.infrastructure.persistence;

import com.paylink.wallet.domain.enums.RefundStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefundRequestJpaRepository extends JpaRepository<RefundRequestEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RefundRequestEntity r WHERE r.refundId = :refundId")
    Optional<RefundRequestEntity> findByIdForUpdate(@Param("refundId") UUID refundId);

    boolean existsByPaymentIdAndStatusIn(UUID paymentId, Collection<RefundStatus> statuses);

    List<RefundRequestEntity> findByStatusOrderByCreatedAtAsc(RefundStatus status);

    List<RefundRequestEntity> findByRequestedByUserIdOrderByCreatedAtDesc(UUID requestedByUserId);
}
