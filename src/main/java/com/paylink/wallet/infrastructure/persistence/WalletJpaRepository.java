package com.paylink.wallet.infrastructure.persistence;

import com.paylink.shared.domain.enums.SharedEnums.WalletType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletJpaRepository extends JpaRepository<WalletEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM WalletEntity w WHERE w.walletId = :walletId")
    Optional<WalletEntity> findByIdForUpdate(@Param("walletId") UUID walletId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM WalletEntity w WHERE w.userId = :userId AND w.walletType = :walletType")
    Optional<WalletEntity> findByUserIdAndWalletTypeForUpdate(
            @Param("userId") UUID userId,
            @Param("walletType") WalletType walletType
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM WalletEntity w WHERE w.walletType = :walletType")
    Optional<WalletEntity> findByWalletTypeForUpdate(@Param("walletType") WalletType walletType);

    Optional<WalletEntity> findByUserIdAndWalletType(UUID userId, WalletType walletType);

    List<WalletEntity> findByUserId(UUID userId);
}
