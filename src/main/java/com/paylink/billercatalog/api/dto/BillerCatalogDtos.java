package com.paylink.billercatalog.api.dto;

import com.paylink.billercatalog.domain.enums.CatalogEnums.*;
import com.paylink.billercatalog.domain.model.*;
import com.paylink.shared.domain.enums.SharedEnums.BillerCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BillerCatalogDtos {

    private BillerCatalogDtos() {}

    @Schema(description = "Request to register a new biller")
    public record CreateBillerRequest(
            @NotBlank @Size(max = 50) @Schema(example = "GASCO") String billerCode,
            @NotBlank @Size(max = 150) @Schema(example = "GasCo Egypt") String name,
            @NotNull BillerCategory category,
            @NotNull BillerProtocol protocol,
            @NotNull ResponseMode responseMode,
            boolean supportsAsyncCallback,
            @Positive @Schema(example = "10") int timeoutSeconds,
            @Positive @Schema(example = "30") int callbackDeadlineMinutes,
            @Schema(example = "Onboarding new utility biller") String reason
    ) {}

    @Schema(description = "Request to update an existing biller")
    public record UpdateBillerRequest(
            @NotBlank @Size(max = 150) String name,
            @NotNull BillerCategory category,
            @NotNull BillerProtocol protocol,
            @NotNull ResponseMode responseMode,
            boolean supportsAsyncCallback,
            @Positive int timeoutSeconds,
            @Positive int callbackDeadlineMinutes,
            String reason
    ) {}

    @Schema(description = "Request to enable or disable a biller or service")
    public record StatusToggleRequest(
            boolean active,
            @NotBlank @Schema(example = "Scheduled maintenance") String reason
    ) {}

    @Schema(description = "Input field definition required by a service")
    public record InputFieldDto(
            @NotBlank String fieldKey,
            @NotBlank String label,
            @NotNull FieldDataType dataType,
            String validationRegex,
            boolean required
    ) {
        public static InputFieldDto from(ServiceInputField f) {
            return new InputFieldDto(f.fieldKey(), f.label(), f.dataType(), f.validationRegex(), f.required());
        }
    }

    @Schema(description = "Tiered fee bracket")
    public record FeeTierDto(
            @NotNull @DecimalMin("0.01") BigDecimal upToAmountEgp,
            @NotNull @DecimalMin("0.00") BigDecimal feeAmountEgp
    ) {
        public static FeeTierDto from(FeeTier t) {
            return new FeeTierDto(t.upToAmount().amount(), t.feeAmount().amount());
        }
    }

    @Schema(description = "Request to create a service under a biller")
    public record CreateServiceRequest(
            @NotBlank @Size(max = 60) @Schema(example = "GAS_MONTHLY") String serviceCode,
            @NotBlank @Size(max = 150) @Schema(example = "Monthly Gas Bill") String name,
            @NotNull FeeModelType feeModelType,
            boolean supportsInquiry,
            @NotNull @DecimalMin("0.01") BigDecimal minAmountEgp,
            @NotNull @DecimalMin("0.01") BigDecimal maxAmountEgp,
            @NotNull @DecimalMin("0.0000") BigDecimal baseFeeValue,
            @NotNull @DecimalMin("0.00") BigDecimal minFeeEgp,
            @Valid List<InputFieldDto> inputFields,
            @Valid List<FeeTierDto> feeTiers,
            String reason
    ) {}

    @Schema(description = "Biller summary response")
    public record BillerResponse(
            UUID billerId, String billerCode, String name, BillerCategory category,
            BillerProtocol protocol, ResponseMode responseMode, boolean supportsAsyncCallback,
            int timeoutSeconds, int callbackDeadlineMinutes, boolean active
    ) {
        public static BillerResponse from(Biller b) {
            return new BillerResponse(
                    b.getBillerId(), b.getBillerCode(), b.getName(), b.getCategory(),
                    b.getProtocol(), b.getResponseMode(), b.isSupportsAsyncCallback(),
                    b.getTimeoutSeconds(), b.getCallbackDeadlineMinutes(), b.isActive()
            );
        }
    }

    @Schema(description = "Service response with required input fields and fee tiers")
    public record ServiceResponse(
            UUID serviceId, UUID billerId, String serviceCode, String name,
            FeeModelType feeModelType, boolean supportsInquiry,
            BigDecimal minAmountEgp, BigDecimal maxAmountEgp,
            BigDecimal baseFeeValue, BigDecimal minFeeEgp, boolean active,
            List<InputFieldDto> inputFields, List<FeeTierDto> feeTiers
    ) {
        public static ServiceResponse from(BillerService s) {
            return new ServiceResponse(
                    s.getServiceId(), s.getBillerId(), s.getServiceCode(), s.getName(),
                    s.getFeeModelType(), s.isSupportsInquiry(),
                    s.getMinAmount().amount(), s.getMaxAmount().amount(),
                    s.getBaseFeeValue(), s.getMinFee().amount(), s.isActive(),
                    s.getInputFields().stream().map(InputFieldDto::from).toList(),
                    s.getFeeTiers().stream().map(FeeTierDto::from).toList()
            );
        }
    }

    @Schema(description = "Request to run a live bill inquiry (FR-8)")
    public record BillInquiryRequest(
            @NotNull UUID serviceId,
            @NotBlank @Schema(example = "1234567890") String billerAccountRef,
            @NotNull Map<String, String> inputPayload,
            boolean agentAssisted
    ) {}

    @Schema(description = "Bill inquiry quote showing due amount, fee, and total")
    public record BillInquiryResponse(
            UUID inquiryId, String billerCode, String serviceCode,
            String billerAccountRef, String billerInquiryRef,
            BigDecimal dueAmountEgp, BigDecimal serviceFeeEgp, BigDecimal totalAmountEgp,
            String currency, UUID appliedPromotionId
    ) {}
}