package com.paylink.billercatalog.domain.model;

import com.paylink.billercatalog.domain.enums.CatalogEnums.FeeModelType;
import com.paylink.billercatalog.domain.exception.BillerCatalogException;
import com.paylink.shared.domain.vo.Money;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class BillerService {

    private final UUID serviceId;
    private final UUID billerId;
    private final String serviceCode;
    private String name;
    private FeeModelType feeModelType;
    private boolean supportsInquiry;
    private Money minAmount;
    private Money maxAmount;
    private BigDecimal baseFeeValue; // Kept as BigDecimal (scale 4) because PERCENTAGE_MIN stores rates like 0.0150
    private Money minFee;
    private boolean active;
    private final List<ServiceInputField> inputFields;
    private final List<FeeTier> feeTiers;

    public BillerService(
            UUID serviceId,
            UUID billerId,
            String serviceCode,
            String name,
            FeeModelType feeModelType,
            boolean supportsInquiry,
            Money minAmount,
            Money maxAmount,
            BigDecimal baseFeeValue,
            Money minFee,
            boolean active,
            List<ServiceInputField> inputFields,
            List<FeeTier> feeTiers
    ) {
        if (serviceCode == null || serviceCode.isBlank()) {
            throw BillerCatalogException.invalidInput("Service code cannot be blank");
        }
        if (name == null || name.isBlank()) {
            throw BillerCatalogException.invalidInput("Service name cannot be blank");
        }
        Objects.requireNonNull(billerId, "Biller ID is required");
        Objects.requireNonNull(feeModelType, "Fee model type is required");
        validateAmounts(minAmount, maxAmount, baseFeeValue, minFee);

        this.serviceId = serviceId != null ? serviceId : UUID.randomUUID();
        this.billerId = billerId;
        this.serviceCode = serviceCode.trim().toUpperCase();
        this.name = name.trim();
        this.feeModelType = feeModelType;
        this.supportsInquiry = supportsInquiry;
        this.minAmount = minAmount;
        this.maxAmount = maxAmount;
        this.baseFeeValue = baseFeeValue;
        this.minFee = minFee;
        this.active = active;
        this.inputFields = inputFields != null ? new ArrayList<>(inputFields) : new ArrayList<>();
        this.feeTiers = feeTiers != null ? new ArrayList<>(feeTiers) : new ArrayList<>();
    }

    private void validateAmounts(Money min, Money max, BigDecimal baseFee, Money minFee) {
        Objects.requireNonNull(min, "minAmount is required");
        Objects.requireNonNull(max, "maxAmount is required");
        Objects.requireNonNull(baseFee, "baseFeeValue is required");
        Objects.requireNonNull(minFee, "minFee is required");

        if (!min.isPositive()) {
            throw BillerCatalogException.invalidInput("Minimum amount must be greater than zero");
        }
        if (max.isLessThan(min)) {
            throw BillerCatalogException.invalidInput("Maximum amount cannot be less than minimum amount");
        }
        if (baseFee.compareTo(BigDecimal.ZERO) < 0) {
            throw BillerCatalogException.invalidInput("Base fee value cannot be negative");
        }
        if (minFee.isLessThan(Money.zero())) {
            throw BillerCatalogException.invalidInput("Minimum fee cannot be negative");
        }
    }

    public void updateDetails(
            String name,
            FeeModelType feeModelType,
            boolean supportsInquiry,
            Money minAmount,
            Money maxAmount,
            BigDecimal baseFeeValue,
            Money minFee
    ) {
        if (name == null || name.isBlank()) {
            throw BillerCatalogException.invalidInput("Service name cannot be blank");
        }
        validateAmounts(minAmount, maxAmount, baseFeeValue, minFee);
        this.name = name.trim();
        this.feeModelType = Objects.requireNonNull(feeModelType, "Fee model type is required");
        this.supportsInquiry = supportsInquiry;
        this.minAmount = minAmount;
        this.maxAmount = maxAmount;
        this.baseFeeValue = baseFeeValue;
        this.minFee = minFee;
    }

    public void validateInputPayload(Map<String, String> payload) {
        Map<String, String> safePayload = payload != null ? payload : Map.of();
        for (ServiceInputField field : inputFields) {
            field.validateValue(safePayload.get(field.fieldKey()));
        }
    }

    public void validatePaymentAmount(Money amount) {
        Objects.requireNonNull(amount, "Amount is required");
        if (amount.isLessThan(minAmount) || amount.isGreaterThan(maxAmount)) {
            throw BillerCatalogException.invalidInput(
                    "Amount " + amount.amount() + " EGP is outside allowed range ["
                            + minAmount.amount() + " - " + maxAmount.amount() + "] EGP"
            );
        }
    }

    public void assertActive() {
        if (!this.active) {
            throw BillerCatalogException.inactive("Service", this.serviceCode);
        }
    }

    public void assertSupportsInquiry() {
        if (!this.supportsInquiry) {
            throw BillerCatalogException.invalidInput(
                    "Service " + this.serviceCode + " does not support live bill inquiry"
            );
        }
    }

    public void activate() { this.active = true; }
    public void disable() { this.active = false; }

    public UUID getServiceId() { return serviceId; }
    public UUID getBillerId() { return billerId; }
    public String getServiceCode() { return serviceCode; }
    public String getName() { return name; }
    public FeeModelType getFeeModelType() { return feeModelType; }
    public boolean isSupportsInquiry() { return supportsInquiry; }
    public Money getMinAmount() { return minAmount; }
    public Money getMaxAmount() { return maxAmount; }
    public BigDecimal getBaseFeeValue() { return baseFeeValue; }
    public Money getMinFee() { return minFee; }
    public boolean isActive() { return active; }
    public List<ServiceInputField> getInputFields() { return Collections.unmodifiableList(inputFields); }
    public List<FeeTier> getFeeTiers() { return Collections.unmodifiableList(feeTiers); }
}