package com.paylink.pricing.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PromotionRepository extends JpaRepository<PromotionEntity, UUID> {

    /** Active promotions of one biller. The time window is checked later by FeePromotion.appliesTo. */
    List<PromotionEntity> findByBillerIdAndActiveTrue(UUID billerId);

    /** For the admin list screen, newest first. */
    List<PromotionEntity> findAllByOrderByStartAtDesc();
}
