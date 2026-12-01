package com.paylink.account.infrastructure.persistence;

import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "system_limit_configs")
public class SystemLimitConfigEntity {

    @Id
    @Column(name = "config_id", nullable = false, updatable = false)
    private UUID configId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tier", nullable = false, unique = true, length = 20)
    private VerificationLevel tier;

    @Column(name = "min_payment_amount_egp", nullable = false, precision = 14, scale = 2)
    private BigDecimal minPaymentAmountEgp;

    @Column(name = "max_single_payment_egp", nullable = false, precision = 14, scale = 2)
    private BigDecimal maxSinglePaymentEgp;

    @Column(name = "daily_payment_limit_egp", nullable = false, precision = 14, scale = 2)
    private BigDecimal dailyPaymentLimitEgp;

    @Column(name = "velocity_max_attempts", nullable = false)
    private int velocityMaxAttempts;

    @Column(name = "velocity_window_seconds", nullable = false)
    private int velocityWindowSeconds;

    @Column(name = "temp_block_duration_minutes", nullable = false)
    private int tempBlockDurationMinutes;

    @Column(name = "agent_commission_rate", nullable = false, precision = 6, scale = 4)
    private BigDecimal agentCommissionRate;

    @Column(name = "daily_limit_timezone", nullable = false, length = 50)
    private String dailyLimitTimezone;

    @Column(name = "updated_by_admin_id")
    private UUID updatedByAdminId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SystemLimitConfigEntity() {
    }

    public UUID getConfigId() { return configId; }
    public VerificationLevel getTier() { return tier; }
    public BigDecimal getMinPaymentAmountEgp() { return minPaymentAmountEgp; }
    public void setMinPaymentAmountEgp(BigDecimal minPaymentAmountEgp) { this.minPaymentAmountEgp = minPaymentAmountEgp; }
    public BigDecimal getMaxSinglePaymentEgp() { return maxSinglePaymentEgp; }
    public void setMaxSinglePaymentEgp(BigDecimal maxSinglePaymentEgp) { this.maxSinglePaymentEgp = maxSinglePaymentEgp; }
    public BigDecimal getDailyPaymentLimitEgp() { return dailyPaymentLimitEgp; }
    public void setDailyPaymentLimitEgp(BigDecimal dailyPaymentLimitEgp) { this.dailyPaymentLimitEgp = dailyPaymentLimitEgp; }
    public int getVelocityMaxAttempts() { return velocityMaxAttempts; }
    public void setVelocityMaxAttempts(int velocityMaxAttempts) { this.velocityMaxAttempts = velocityMaxAttempts; }
    public int getVelocityWindowSeconds() { return velocityWindowSeconds; }
    public void setVelocityWindowSeconds(int velocityWindowSeconds) { this.velocityWindowSeconds = velocityWindowSeconds; }
    public int getTempBlockDurationMinutes() { return tempBlockDurationMinutes; }
    public void setTempBlockDurationMinutes(int tempBlockDurationMinutes) { this.tempBlockDurationMinutes = tempBlockDurationMinutes; }
    public BigDecimal getAgentCommissionRate() { return agentCommissionRate; }
    public void setAgentCommissionRate(BigDecimal agentCommissionRate) { this.agentCommissionRate = agentCommissionRate; }
    public String getDailyLimitTimezone() { return dailyLimitTimezone; }
    public UUID getUpdatedByAdminId() { return updatedByAdminId; }
    public void setUpdatedByAdminId(UUID updatedByAdminId) { this.updatedByAdminId = updatedByAdminId; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
