package com.paylink.billercatalog.api;

import com.paylink.billercatalog.api.dto.BillerCatalogDtos.*;
import com.paylink.billercatalog.application.BillInquiryService;
import com.paylink.billercatalog.application.BillerCatalogQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/catalog")
@Tag(name = "Biller Catalog", description = "Customer endpoints to browse billers, services, input fields, and run bill inquiries")
public class BillerCatalogController {

    private final BillerCatalogQueryService queryService;
    private final BillInquiryService inquiryService;

    public BillerCatalogController(BillerCatalogQueryService queryService, BillInquiryService inquiryService) {
        this.queryService = queryService;
        this.inquiryService = inquiryService;
    }

    @GetMapping("/billers")
    @Operation(summary = "List active billers (FR-7)")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Billers retrieved")})
    public ResponseEntity<List<BillerResponse>> listActiveBillers() {
        var result = queryService.listBillers(true).stream().map(BillerResponse::from).toList();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/billers/{billerId}/services")
    @Operation(summary = "List active services and required input fields for a biller (FR-7)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Services retrieved"),
            @ApiResponse(responseCode = "400", description = "Biller not found")
    })
    public ResponseEntity<List<ServiceResponse>> listBillerServices(@PathVariable UUID billerId) {
        var result = queryService.listServicesForBiller(billerId, true).stream()
                .map(ServiceResponse::from).toList();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/services/{serviceId}")
    @Operation(summary = "Get service details and required input fields (FR-7)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Service retrieved"),
            @ApiResponse(responseCode = "400", description = "Service not found")
    })
    public ResponseEntity<ServiceResponse> getService(@PathVariable UUID serviceId) {
        return ResponseEntity.ok(ServiceResponse.from(queryService.getService(serviceId)));
    }

    @PostMapping("/inquiries")
    @Operation(summary = "Run a live bill inquiry and preview due amount, fee, and total (FR-8)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Inquiry succeeded"),
            @ApiResponse(responseCode = "400", description = "Validation failed or biller rejected inquiry")
    })
    public ResponseEntity<BillInquiryResponse> inquireBill(
            @RequestHeader(value = "X-User-Id") UUID userId,
            @Valid @RequestBody BillInquiryRequest request
    ) {
        var quote = inquiryService.executeInquiry(
                userId, request.serviceId(), request.billerAccountRef(),
                request.inputPayload(), request.agentAssisted()
        );
        return ResponseEntity.ok(new BillInquiryResponse(
                quote.inquiryId(), quote.billerCode(), quote.serviceCode(),
                quote.billerAccountRef(), quote.billerInquiryRef(),
                quote.dueAmount().amount(), quote.serviceFee().amount(), quote.totalAmount().amount(),
                quote.totalAmount().currency(), quote.appliedPromotionId()
        ));
    }
}