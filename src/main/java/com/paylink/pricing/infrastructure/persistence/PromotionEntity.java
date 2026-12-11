package com.paylink.pricing.infrastructure.persistence;

import com.paylink.pricing.domain.model.FeePromotion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Maps the promotions table (V3). Plain data holder; the rules live in FeePromotion. */
@Entity
@Table(name = "promotions")
public class PromotionEntity {

    @Id
    @Column(name = "promotion_id", nullable = false, updatable = false)
    private UUID promotionId;

    @Column(name = "biller_id", nullable = false)
    private UUID billerId;

    @Column(name = "service_id")
    private UUID serviceId;

    @Column(name = "created_by_admin_id", nullable = false, updatable = false)
    private UUID createdByAdminId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "discount_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPercentage;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected PromotionEntity() {
    }

    public PromotionEntity(
            UUID promotionId,
            UUID billerId,
            UUID serviceId,
            UUID createdByAdminId,
            String name,
            BigDecimal discountPercentage,
            Instant startAt,
            Instant endAt,
            boolean active
    ) {
        this.promotionId = promotionId;
        this.billerId = billerId;
        this.serviceId = serviceId;
        this.createdByAdminId = createdByAdminId;
        this.name = name;
        this.discountPercentage = discountPercentage;
        this.startAt = startAt;
        this.endAt = endAt;
        this.active = active;
    }

    /** Converts the DB row into the domain object that holds the business rules. */
    public FeePromotion toDomain() {
        return new FeePromotion(promotionId, billerId, serviceId, discountPercentage, startAt, endAt, active);
    }

    public UUID getPromotionId() { return promotionId; }
    public UUID getBillerId() { return billerId; }
    public void setBillerId(UUID billerId) { this.billerId = billerId; }
    public UUID getServiceId() { return serviceId; }
    public void setServiceId(UUID serviceId) { this.serviceId = serviceId; }
    public UUID getCreatedByAdminId() { return createdByAdminId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getDiscountPercentage() { return discountPercentage; }
    public void setDiscountPercentage(BigDecimal discountPercentage) { this.discountPercentage = discountPercentage; }
    public Instant getStartAt() { return startAt; }
    public void setStartAt(Instant startAt) { this.startAt = startAt; }
    public Instant getEndAt() { return endAt; }
    public void setEndAt(Instant endAt) { this.endAt = endAt; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
