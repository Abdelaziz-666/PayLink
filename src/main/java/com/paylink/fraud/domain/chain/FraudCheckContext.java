package com.paylink.fraud.domain.chain;

import com.paylink.fraud.domain.port.FraudCheckDataSource;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AccountCompliancePort.CustomerTierSnapshot;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The single object passed along the chain: the payment being checked plus access to data.
 * The customer's limits are loaded once, the first time a check asks for them.
 */
public class FraudCheckContext {

    private final UUID actorUserId;
    private final UUID customerId;
    private final Money totalAmount;
    private final Instant now;
    private final FraudCheckDataSource dataSource;

    private CustomerTierSnapshot tier;
    private boolean tierLoaded;

    public FraudCheckContext(UUID actorUserId, UUID customerId, Money totalAmount, Instant now, FraudCheckDataSource dataSource) {
        this.actorUserId = Objects.requireNonNull(actorUserId, "actorUserId cannot be null");
        this.customerId = customerId;
        this.totalAmount = Objects.requireNonNull(totalAmount, "totalAmount cannot be null");
        this.now = Objects.requireNonNull(now, "now cannot be null");
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource cannot be null");
    }

    public UUID actorUserId() { return actorUserId; }

    /** Null for a walk-in customer paid through an agent: customer-level checks are skipped then. */
    public UUID customerId() { return customerId; }

    public Money totalAmount() { return totalAmount; }

    public Instant now() { return now; }

    public FraudCheckDataSource dataSource() { return dataSource; }

    /** The customer's limits, or null when there is no customer. Loaded once and cached. */
    public CustomerTierSnapshot tier() {
        if (!tierLoaded) {
            tier = customerId == null ? null : dataSource.loadTier(customerId);
            tierLoaded = true;
        }
        return tier;
    }
}
