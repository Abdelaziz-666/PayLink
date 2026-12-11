package com.paylink.pricing.application;

import com.paylink.pricing.domain.model.FeePromotion;
import com.paylink.pricing.infrastructure.persistence.PromotionEntity;
import com.paylink.pricing.infrastructure.persistence.PromotionRepository;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Admin use cases for promotions (FR-24 / US #24, Scenarios 6 to 8). */
@Service
public class PromotionAdminService {

    private final PromotionRepository promotionRepository;
    private final ObjectProvider<AuditLogPort> auditLogPortProvider;

    public PromotionAdminService(PromotionRepository promotionRepository, ObjectProvider<AuditLogPort> auditLogPortProvider) {
        this.promotionRepository = promotionRepository;
        this.auditLogPortProvider = auditLogPortProvider;
    }

    @Transactional
    public PromotionEntity create(
            UUID adminUserId,
            String name,
            UUID billerId,
            UUID serviceId,
            BigDecimal discountPercentage,
            Instant startAt,
            Instant endAt
    ) {
        BigDecimal percentage = validate(adminUserId, name, billerId, serviceId, discountPercentage, startAt, endAt);

        PromotionEntity entity = new PromotionEntity(
                UUID.randomUUID(), billerId, serviceId, adminUserId, name.trim(), percentage, startAt, endAt, true);
        PromotionEntity saved = saveChecked(entity);

        audit(adminUserId, "PROMOTION_CREATED", saved.getPromotionId(), null, snapshot(saved), "Admin created fee promotion");
        return saved;
    }

    @Transactional
    public PromotionEntity update(
            UUID promotionId,
            UUID adminUserId,
            String name,
            UUID billerId,
            UUID serviceId,
            BigDecimal discountPercentage,
            Instant startAt,
            Instant endAt
    ) {
        BigDecimal percentage = validate(adminUserId, name, billerId, serviceId, discountPercentage, startAt, endAt);
        PromotionEntity entity = findOrThrow(promotionId);
        Map<String, Object> before = snapshot(entity);

        entity.setName(name.trim());
        entity.setBillerId(billerId);
        entity.setServiceId(serviceId);
        entity.setDiscountPercentage(percentage);
        entity.setStartAt(startAt);
        entity.setEndAt(endAt);
        PromotionEntity saved = saveChecked(entity);

        audit(adminUserId, "PROMOTION_UPDATED", promotionId, before, snapshot(saved), "Admin updated fee promotion");
        return saved;
    }

    @Transactional
    public PromotionEntity setActive(UUID promotionId, UUID adminUserId, boolean active) {
        if (adminUserId == null) {
            throw new IllegalArgumentException("adminUserId is required");
        }
        PromotionEntity entity = findOrThrow(promotionId);
        Map<String, Object> before = snapshot(entity);

        entity.setActive(active);
        PromotionEntity saved = promotionRepository.save(entity);

        audit(adminUserId, active ? "PROMOTION_ACTIVATED" : "PROMOTION_DEACTIVATED",
                promotionId, before, snapshot(saved), "Admin changed promotion status");
        return saved;
    }

    @Transactional(readOnly = true)
    public PromotionEntity get(UUID promotionId) {
        return findOrThrow(promotionId);
    }

    @Transactional(readOnly = true)
    public List<PromotionEntity> list() {
        return promotionRepository.findAllByOrderByStartAtDesc();
    }

    /**
     * Rejects bad input BEFORE touching the database, so the active configuration is never corrupted
     * (US #24 Scenario 7). Reuses the FeePromotion constructor for the percentage and date rules.
     */
    private BigDecimal validate(
            UUID adminUserId, String name, UUID billerId, UUID serviceId,
            BigDecimal discountPercentage, Instant startAt, Instant endAt
    ) {
        if (adminUserId == null) {
            throw new IllegalArgumentException("adminUserId is required");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is required");
        }
        if (name.trim().length() > 150) {
            throw new IllegalArgumentException("name must be at most 150 characters");
        }
        if (billerId == null || discountPercentage == null || startAt == null || endAt == null) {
            throw new IllegalArgumentException("billerId, discountPercentage, startAt and endAt are required");
        }
        BigDecimal percentage = discountPercentage.setScale(2, RoundingMode.HALF_UP);
        new FeePromotion(UUID.randomUUID(), billerId, serviceId, percentage, startAt, endAt, true);
        return percentage;
    }

    private PromotionEntity saveChecked(PromotionEntity entity) {
        try {
            return promotionRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalArgumentException("billerId, serviceId or adminUserId does not reference an existing record");
        }
    }

    private PromotionEntity findOrThrow(UUID promotionId) {
        return promotionRepository.findById(promotionId)
                .orElseThrow(() -> new IllegalArgumentException("Promotion not found: " + promotionId));
    }

    /** HashMap on purpose: Map.of() rejects null values and serviceId can be null. */
    private Map<String, Object> snapshot(PromotionEntity e) {
        Map<String, Object> map = new HashMap<>();
        map.put("name", e.getName());
        map.put("billerId", e.getBillerId().toString());
        map.put("serviceId", e.getServiceId() == null ? null : e.getServiceId().toString());
        map.put("discountPercentage", e.getDiscountPercentage().toPlainString());
        map.put("startAt", e.getStartAt().toString());
        map.put("endAt", e.getEndAt().toString());
        map.put("active", e.isActive());
        return map;
    }

    private void audit(UUID adminUserId, String actionType, UUID promotionId,
                       Map<String, Object> oldValue, Map<String, Object> newValue, String reason) {
        AuditLogPort auditLogPort = auditLogPortProvider.getIfAvailable();
        if (auditLogPort != null) {
            auditLogPort.record(new AuditCommand(
                    adminUserId, null, "USER", actionType, "PROMOTION", promotionId,
                    null, oldValue, newValue, reason));
        }
    }
}
