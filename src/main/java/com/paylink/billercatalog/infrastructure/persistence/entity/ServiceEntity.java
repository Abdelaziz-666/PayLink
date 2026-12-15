package com.paylink.billercatalog.infrastructure.persistence.entity;

import com.paylink.billercatalog.domain.enums.CatalogEnums.FeeModelType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "services")
public class ServiceEntity {

    @Id
    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Column(name = "biller_id", nullable = false)
    private UUID billerId;

    @Column(name = "service_code", nullable = false, unique = true, length = 60)
    private String serviceCode;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "fee_model_type", nullable = false, length = 30)
    private FeeModelType feeModelType;

    @Column(name = "supports_inquiry", nullable = false)
    private boolean supportsInquiry;

    @Column(name = "min_amount_egp", nullable = false, precision = 14, scale = 2)
    private BigDecimal minAmountEgp;

    @Column(name = "max_amount_egp", nullable = false, precision = 14, scale = 2)
    private BigDecimal maxAmountEgp;

    @Column(name = "base_fee_value", nullable = false, precision = 14, scale = 4)
    private BigDecimal baseFeeValue;

    @Column(name = "min_fee_egp", nullable = false, precision = 14, scale = 2)
    private BigDecimal minFeeEgp;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @OneToMany(mappedBy = "service", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<ServiceInputFieldEntity> inputFields = new ArrayList<>();

    @OneToMany(mappedBy = "service", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<FeeTierEntity> feeTiers = new ArrayList<>();

    protected ServiceEntity() {}

    public ServiceEntity(UUID serviceId, UUID billerId, String serviceCode, String name,
                         FeeModelType feeModelType, boolean supportsInquiry,
                         BigDecimal minAmountEgp, BigDecimal maxAmountEgp,
                         BigDecimal baseFeeValue, BigDecimal minFeeEgp, boolean active) {
        this.serviceId = serviceId;
        this.billerId = billerId;
        this.serviceCode = serviceCode;
        this.name = name;
        this.feeModelType = feeModelType;
        this.supportsInquiry = supportsInquiry;
        this.minAmountEgp = minAmountEgp;
        this.maxAmountEgp = maxAmountEgp;
        this.baseFeeValue = baseFeeValue;
        this.minFeeEgp = minFeeEgp;
        this.active = active;
    }

    public UUID getServiceId() { return serviceId; }
    public UUID getBillerId() { return billerId; }
    public String getServiceCode() { return serviceCode; }
    public String getName() { return name; }
    public FeeModelType getFeeModelType() { return feeModelType; }
    public boolean isSupportsInquiry() { return supportsInquiry; }
    public BigDecimal getMinAmountEgp() { return minAmountEgp; }
    public BigDecimal getMaxAmountEgp() { return maxAmountEgp; }
    public BigDecimal getBaseFeeValue() { return baseFeeValue; }
    public BigDecimal getMinFeeEgp() { return minFeeEgp; }
    public boolean isActive() { return active; }
    public List<ServiceInputFieldEntity> getInputFields() { return inputFields; }
    public List<FeeTierEntity> getFeeTiers() { return feeTiers; }
}