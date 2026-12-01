package com.paylink.account.domain.model;

import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import com.paylink.shared.domain.vo.Money;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class CustomerProfile {

    public static final Money DEFAULT_BASIC_DAILY_LIMIT = Money.ofEgp("5000.00");

    private final UUID customerId;
    private VerificationLevel verificationLevel;
    private Money dailyLimit;
    private int limitExceededCount;
    private Instant verifiedAt;

    public CustomerProfile(
            UUID customerId,
            VerificationLevel verificationLevel,
            Money dailyLimit,
            int limitExceededCount,
            Instant verifiedAt
    ) {
        this.customerId = Objects.requireNonNull(customerId, "customerId cannot be null");
        this.verificationLevel = Objects.requireNonNull(verificationLevel, "verificationLevel cannot be null");
        this.dailyLimit = Objects.requireNonNull(dailyLimit, "dailyLimit cannot be null");
        if (!dailyLimit.isPositive()) {
            throw new IllegalArgumentException("dailyLimit must be positive");
        }
        if (limitExceededCount < 0) {
            throw new IllegalArgumentException("limitExceededCount cannot be negative");
        }
        this.limitExceededCount = limitExceededCount;
        this.verifiedAt = verifiedAt;
    }

    public static CustomerProfile createBasic(UUID customerId) {
        return new CustomerProfile(
                customerId,
                VerificationLevel.BASIC,
                DEFAULT_BASIC_DAILY_LIMIT,
                0,
                null
        );
    }

    public boolean canSpendToday(Money dailyCommitted, Money requestedAmount) {
        Objects.requireNonNull(dailyCommitted, "dailyCommitted cannot be null");
        Objects.requireNonNull(requestedAmount, "requestedAmount cannot be null");
        if (!requestedAmount.isPositive()) {
            throw new IllegalArgumentException("requestedAmount must be positive");
        }
        Money projectedTotal = dailyCommitted.add(requestedAmount);
        return !projectedTotal.isGreaterThan(this.dailyLimit);
    }

    public void recordLimitExceeded() {
        this.limitExceededCount++;
    }

    public void upgradeToVerified(Money verifiedDailyLimit, Instant verifiedAt) {
        Objects.requireNonNull(verifiedDailyLimit, "verifiedDailyLimit cannot be null");
        Objects.requireNonNull(verifiedAt, "verifiedAt cannot be null");
        if (!verifiedDailyLimit.isPositive()) {
            throw new IllegalArgumentException("verifiedDailyLimit must be positive");
        }
        if (this.verificationLevel == VerificationLevel.VERIFIED) {
            return;
        }
        this.verificationLevel = VerificationLevel.VERIFIED;
        this.dailyLimit = verifiedDailyLimit;
        this.verifiedAt = verifiedAt;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public VerificationLevel getVerificationLevel() {
        return verificationLevel;
    }

    public Money getDailyLimit() {
        return dailyLimit;
    }

    public int getLimitExceededCount() {
        return limitExceededCount;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }
}