package com.paylink.billercatalog.api;

import com.paylink.billercatalog.api.dto.BillerCatalogDtos.*;
import com.paylink.billercatalog.application.BillerCatalogAdminService;
import com.paylink.billercatalog.application.BillerCatalogQueryService;
import com.paylink.billercatalog.domain.model.FeeTier;
import com.paylink.billercatalog.domain.model.ServiceInputField;
import com.paylink.shared.domain.vo.Money;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/catalog")
@Tag(name = "Admin - Biller Catalog", description = "Admin endpoints to add, edit, and enable/disable billers and services (FR-6)")
public class BillerCatalogAdminController {

    private final BillerCatalogAdminService adminService;
    private final BillerCatalogQueryService queryService;

    public BillerCatalogAdminController(BillerCatalogAdminService adminService, BillerCatalogQueryService queryService) {
        this.adminService = adminService;
        this.queryService = queryService;
    }

    @GetMapping("/billers")
    @Operation(summary = "List all billers including disabled ones")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "All billers retrieved")})
    public ResponseEntity<List<BillerResponse>> listAllBillers() {
        return ResponseEntity.ok(queryService.listBillers(false).stream().map(BillerResponse::from).toList());
    }

    @PostMapping("/billers")
    @Operation(summary = "Add a new biller (FR-6)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Biller created"),
            @ApiResponse(responseCode = "400", description = "Duplicate code or invalid input")
    })
    public ResponseEntity<BillerResponse> createBiller(
            @RequestHeader("X-Admin-User-Id") UUID adminUserId,
            @Valid @RequestBody CreateBillerRequest req
    ) {
        var biller = adminService.createBiller(
                adminUserId, req.billerCode(), req.name(), req.category(), req.protocol(),
                req.responseMode(), req.supportsAsyncCallback(), req.timeoutSeconds(),
                req.callbackDeadlineMinutes(), req.reason()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(BillerResponse.from(biller));
    }

    @PutMapping("/billers/{billerId}")
    @Operation(summary = "Edit an existing biller (FR-6)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Biller updated"),
            @ApiResponse(responseCode = "400", description = "Not found or invalid input")
    })
    public ResponseEntity<BillerResponse> updateBiller(
            @RequestHeader("X-Admin-User-Id") UUID adminUserId,
            @PathVariable UUID billerId,
            @Valid @RequestBody UpdateBillerRequest req
    ) {
        var biller = adminService.updateBiller(
                adminUserId, billerId, req.name(), req.category(), req.protocol(),
                req.responseMode(), req.supportsAsyncCallback(), req.timeoutSeconds(),
                req.callbackDeadlineMinutes(), req.reason()
        );
        return ResponseEntity.ok(BillerResponse.from(biller));
    }

    @PatchMapping("/billers/{billerId}/status")
    @Operation(summary = "Enable or disable a biller (FR-6)")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Biller status updated")})
    public ResponseEntity<BillerResponse> toggleBillerStatus(
            @RequestHeader("X-Admin-User-Id") UUID adminUserId,
            @PathVariable UUID billerId,
            @Valid @RequestBody StatusToggleRequest req
    ) {
        var biller = adminService.setBillerStatus(adminUserId, billerId, req.active(), req.reason());
        return ResponseEntity.ok(BillerResponse.from(biller));
    }

    @PostMapping("/billers/{billerId}/services")
    @Operation(summary = "Add a new service under a biller (FR-6)")
    @ApiResponses({@ApiResponse(responseCode = "201", description = "Service created")})
    public ResponseEntity<ServiceResponse> createService(
            @RequestHeader("X-Admin-User-Id") UUID adminUserId,
            @PathVariable UUID billerId,
            @Valid @RequestBody CreateServiceRequest req
    ) {
        List<ServiceInputField> fields = req.inputFields() == null ? List.of() : req.inputFields().stream()
                .map(f -> new ServiceInputField(null, billerId, f.fieldKey(), f.label(),
                        f.dataType(), f.validationRegex(), f.required()))
                .toList();
        List<FeeTier> tiers = req.feeTiers() == null ? List.of() : req.feeTiers().stream()
                .map(t -> new FeeTier(null, billerId, Money.ofEgp(t.upToAmountEgp()), Money.ofEgp(t.feeAmountEgp())))
                .toList();

        var service = adminService.createService(
                adminUserId, billerId, req.serviceCode(), req.name(), req.feeModelType(),
                req.supportsInquiry(), Money.ofEgp(req.minAmountEgp()), Money.ofEgp(req.maxAmountEgp()),
                req.baseFeeValue(), Money.ofEgp(req.minFeeEgp()), fields, tiers, req.reason()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ServiceResponse.from(service));
    }

    @PatchMapping("/services/{serviceId}/status")
    @Operation(summary = "Enable or disable a service (FR-6)")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Service status updated")})
    public ResponseEntity<ServiceResponse> toggleServiceStatus(
            @RequestHeader("X-Admin-User-Id") UUID adminUserId,
            @PathVariable UUID serviceId,
            @Valid @RequestBody StatusToggleRequest req
    ) {
        var service = adminService.setServiceStatus(adminUserId, serviceId, req.active(), req.reason());
        return ResponseEntity.ok(ServiceResponse.from(service));
    }
}