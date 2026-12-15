package com.paylink.billercatalog.domain.model;

import com.paylink.billercatalog.domain.enums.CatalogEnums.BillerProtocol;
import com.paylink.billercatalog.domain.enums.CatalogEnums.ResponseMode;
import com.paylink.billercatalog.domain.exception.BillerCatalogException;
import com.paylink.shared.domain.enums.SharedEnums.BillerCategory;

import java.util.Objects;
import java.util.UUID;

public class Biller {

    private final UUID billerId;
    private final String billerCode;
    private String name;
    private BillerCategory category;
    private BillerProtocol protocol;
    private ResponseMode responseMode;
    private boolean supportsAsyncCallback;
    private int timeoutSeconds;
    private int callbackDeadlineMinutes;
    private boolean active;

    public Biller(
            UUID billerId,
            String billerCode,
            String name,
            BillerCategory category,
            BillerProtocol protocol,
            ResponseMode responseMode,
            boolean supportsAsyncCallback,
            int timeoutSeconds,
            int callbackDeadlineMinutes,
            boolean active
    ) {
        if (billerCode == null || billerCode.isBlank()) {
            throw BillerCatalogException.invalidInput("Biller code cannot be blank");
        }
        if (name == null || name.isBlank()) {
            throw BillerCatalogException.invalidInput("Biller name cannot be blank");
        }
        if (timeoutSeconds <= 0) {
            throw BillerCatalogException.invalidInput("Timeout seconds must be greater than zero");
        }
        if (callbackDeadlineMinutes <= 0) {
            throw BillerCatalogException.invalidInput("Callback deadline minutes must be greater than zero");
        }
        if (responseMode == ResponseMode.ASYNCHRONOUS && !supportsAsyncCallback) {
            throw BillerCatalogException.invalidInput("Asynchronous billers must support callbacks");
        }

        this.billerId = billerId != null ? billerId : UUID.randomUUID();
        this.billerCode = billerCode.trim().toUpperCase();
        this.name = name.trim();
        this.category = Objects.requireNonNull(category, "Category is required");
        this.protocol = Objects.requireNonNull(protocol, "Protocol is required");
        this.responseMode = Objects.requireNonNull(responseMode, "Response mode is required");
        this.supportsAsyncCallback = supportsAsyncCallback;
        this.timeoutSeconds = timeoutSeconds;
        this.callbackDeadlineMinutes = callbackDeadlineMinutes;
        this.active = active;
    }

    public void updateDetails(
            String name,
            BillerCategory category,
            BillerProtocol protocol,
            ResponseMode responseMode,
            boolean supportsAsyncCallback,
            int timeoutSeconds,
            int callbackDeadlineMinutes
    ) {
        if (name == null || name.isBlank()) {
            throw BillerCatalogException.invalidInput("Biller name cannot be blank");
        }
        if (timeoutSeconds <= 0 || callbackDeadlineMinutes <= 0) {
            throw BillerCatalogException.invalidInput("Timeout and callback deadline must be positive");
        }
        if (responseMode == ResponseMode.ASYNCHRONOUS && !supportsAsyncCallback) {
            throw BillerCatalogException.invalidInput("Asynchronous billers must support callbacks");
        }
        this.name = name.trim();
        this.category = Objects.requireNonNull(category, "Category is required");
        this.protocol = Objects.requireNonNull(protocol, "Protocol is required");
        this.responseMode = Objects.requireNonNull(responseMode, "Response mode is required");
        this.supportsAsyncCallback = supportsAsyncCallback;
        this.timeoutSeconds = timeoutSeconds;
        this.callbackDeadlineMinutes = callbackDeadlineMinutes;
    }

    public void activate() {
        this.active = true;
    }

    public void disable() {
        this.active = false;
    }

    public void assertActive() {
        if (!this.active) {
            throw BillerCatalogException.inactive("Biller", this.billerCode);
        }
    }

    public UUID getBillerId() { return billerId; }
    public String getBillerCode() { return billerCode; }
    public String getName() { return name; }
    public BillerCategory getCategory() { return category; }
    public BillerProtocol getProtocol() { return protocol; }
    public ResponseMode getResponseMode() { return responseMode; }
    public boolean isSupportsAsyncCallback() { return supportsAsyncCallback; }
    public int getTimeoutSeconds() { return timeoutSeconds; }
    public int getCallbackDeadlineMinutes() { return callbackDeadlineMinutes; }
    public boolean isActive() { return active; }
}