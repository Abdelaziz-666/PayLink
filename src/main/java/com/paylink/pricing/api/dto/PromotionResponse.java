package com.paylink.pricing.api.dto;

import com.paylink.pricing.infrastructure.persistence.PromotionEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PromotionResponse(
        UUID promotionId,
        String name,
        UUID billerId,
        UUID serviceId,
        BigDecimal discountPercentage,
        Instant startAt,
        Instant endAt,
        boolean active,
        UUID createdByAdminId
) {
    public static PromotionResponse from(PromotionEntity e) {
        return new PromotionResponse(
                e.getPromotionId(), e.getName(), e.getBillerId(), e.getServiceId(),
                e.getDiscountPercentage(), e.getStartAt(), e.getEndAt(),
                e.isActive(), e.getCreatedByAdminId()
        );
    }
}
