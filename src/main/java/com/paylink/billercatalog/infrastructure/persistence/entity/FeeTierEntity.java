package com.paylink.billercatalog.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "fee_tiers")
public class FeeTierEntity {

    @Id
    @Column(name = "tier_id", nullable = false)
    private UUID tierId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id", nullable = false)
    private ServiceEntity service;

    @Column(name = "up_to_amount_egp", nullable = false, precision = 14, scale = 2)
    private BigDecimal upToAmountEgp;

    @Column(name = "fee_amount_egp", nullable = false, precision = 14, scale = 2)
    private BigDecimal feeAmountEgp;

    protected FeeTierEntity() {}

    public FeeTierEntity(UUID tierId, ServiceEntity service, BigDecimal upToAmountEgp, BigDecimal feeAmountEgp) {
        this.tierId = tierId;
        this.service = service;
        this.upToAmountEgp = upToAmountEgp;
        this.feeAmountEgp = feeAmountEgp;
    }

    public UUID getTierId() { return tierId; }
    public ServiceEntity getService() { return service; }
    public BigDecimal getUpToAmountEgp() { return upToAmountEgp; }
    public BigDecimal getFeeAmountEgp() { return feeAmountEgp; }
}