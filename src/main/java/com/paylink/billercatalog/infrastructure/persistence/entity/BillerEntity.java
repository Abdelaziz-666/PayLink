package com.paylink.billercatalog.infrastructure.persistence.entity;

import com.paylink.billercatalog.domain.enums.CatalogEnums.BillerProtocol;
import com.paylink.billercatalog.domain.enums.CatalogEnums.ResponseMode;
import com.paylink.shared.domain.enums.SharedEnums.BillerCategory;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "billers")
public class BillerEntity {

    @Id
    @Column(name = "biller_id", nullable = false)
    private UUID billerId;

    @Column(name = "biller_code", nullable = false, unique = true, length = 50)
    private String billerCode;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 40)
    private BillerCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "protocol", nullable = false, length = 30)
    private BillerProtocol protocol;

    @Enumerated(EnumType.STRING)
    @Column(name = "response_mode", nullable = false, length = 30)
    private ResponseMode responseMode;

    @Column(name = "supports_async_callback", nullable = false)
    private boolean supportsAsyncCallback;

    @Column(name = "timeout_seconds", nullable = false)
    private int timeoutSeconds;

    @Column(name = "callback_deadline_minutes", nullable = false)
    private int callbackDeadlineMinutes;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected BillerEntity() {}

    public BillerEntity(UUID billerId, String billerCode, String name, BillerCategory category,
                        BillerProtocol protocol, ResponseMode responseMode, boolean supportsAsyncCallback,
                        int timeoutSeconds, int callbackDeadlineMinutes, boolean active) {
        this.billerId = billerId;
        this.billerCode = billerCode;
        this.name = name;
        this.category = category;
        this.protocol = protocol;
        this.responseMode = responseMode;
        this.supportsAsyncCallback = supportsAsyncCallback;
        this.timeoutSeconds = timeoutSeconds;
        this.callbackDeadlineMinutes = callbackDeadlineMinutes;
        this.active = active;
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