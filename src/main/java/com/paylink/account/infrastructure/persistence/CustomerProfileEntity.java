package com.paylink.account.infrastructure.persistence;

import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customer_profiles")
public class CustomerProfileEntity {

    @Id
    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_level", nullable = false, length = 20)
    private VerificationLevel verificationLevel;

    @Column(name = "daily_limit_egp", nullable = false, precision = 14, scale = 2)
    private BigDecimal dailyLimitEgp;

    @Column(name = "limit_exceeded_count", nullable = false)
    private int limitExceededCount;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    protected CustomerProfileEntity() {
    }

    public CustomerProfileEntity(
            UUID customerId,
            VerificationLevel verificationLevel,
            BigDecimal dailyLimitEgp,
            int limitExceededCount,
            Instant verifiedAt
    ) {
        this.customerId = customerId;
        this.verificationLevel = verificationLevel;
        this.dailyLimitEgp = dailyLimitEgp;
        this.limitExceededCount = limitExceededCount;
        this.verifiedAt = verifiedAt;
    }

    public UUID getCustomerId() { return customerId; }
    public VerificationLevel getVerificationLevel() { return verificationLevel; }
    public void setVerificationLevel(VerificationLevel verificationLevel) { this.verificationLevel = verificationLevel; }
    public BigDecimal getDailyLimitEgp() { return dailyLimitEgp; }
    public void setDailyLimitEgp(BigDecimal dailyLimitEgp) { this.dailyLimitEgp = dailyLimitEgp; }
    public int getLimitExceededCount() { return limitExceededCount; }
    public void setLimitExceededCount(int limitExceededCount) { this.limitExceededCount = limitExceededCount; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
}
