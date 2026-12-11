package com.paylink.pricing.api;

import com.paylink.pricing.api.dto.AdminActionRequest;
import com.paylink.pricing.api.dto.PromotionRequest;
import com.paylink.pricing.api.dto.PromotionResponse;
import com.paylink.pricing.application.PromotionAdminService;
import com.paylink.pricing.infrastructure.persistence.PromotionEntity;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/promotions")
public class AdminPromotionController {

    private final PromotionAdminService promotionAdminService;

    public AdminPromotionController(PromotionAdminService promotionAdminService) {
        this.promotionAdminService = promotionAdminService;
    }

    @PostMapping
    public ResponseEntity<PromotionResponse> create(@Valid @RequestBody PromotionRequest req) {
        PromotionEntity created = promotionAdminService.create(
                req.adminUserId(), req.name(), req.billerId(), req.serviceId(),
                req.discountPercentage(), req.startAt(), req.endAt());
        return ResponseEntity.status(HttpStatus.CREATED).body(PromotionResponse.from(created));
    }

    @GetMapping
    public ResponseEntity<List<PromotionResponse>> list() {
        return ResponseEntity.ok(promotionAdminService.list().stream().map(PromotionResponse::from).toList());
    }

    @GetMapping("/{promotionId}")
    public ResponseEntity<PromotionResponse> get(@PathVariable UUID promotionId) {
        return ResponseEntity.ok(PromotionResponse.from(promotionAdminService.get(promotionId)));
    }

    @PutMapping("/{promotionId}")
    public ResponseEntity<PromotionResponse> update(
            @PathVariable UUID promotionId,
            @Valid @RequestBody PromotionRequest req
    ) {
        PromotionEntity updated = promotionAdminService.update(
                promotionId, req.adminUserId(), req.name(), req.billerId(), req.serviceId(),
                req.discountPercentage(), req.startAt(), req.endAt());
        return ResponseEntity.ok(PromotionResponse.from(updated));
    }

    @PostMapping("/{promotionId}/activate")
    public ResponseEntity<PromotionResponse> activate(
            @PathVariable UUID promotionId,
            @Valid @RequestBody AdminActionRequest req
    ) {
        return ResponseEntity.ok(PromotionResponse.from(
                promotionAdminService.setActive(promotionId, req.adminUserId(), true)));
    }

    @PostMapping("/{promotionId}/deactivate")
    public ResponseEntity<PromotionResponse> deactivate(
            @PathVariable UUID promotionId,
            @Valid @RequestBody AdminActionRequest req
    ) {
        return ResponseEntity.ok(PromotionResponse.from(
                promotionAdminService.setActive(promotionId, req.adminUserId(), false)));
    }
}
