package com.paylink.fraud.domain.port;

import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AccountCompliancePort.CustomerTierSnapshot;

import java.time.Instant;
import java.util.UUID;

/**
 * Everything the fraud checks need to know or do outside their own logic.
 * The checks only talk to this interface, so they stay plain Java and are easy to unit test.
 */
public interface FraudCheckDataSource {

    /** True if the user is currently blocked (manually or by the velocity rule). */
    boolean isUserBlocked(UUID userId);

    /** The customer's live limits (single, daily, velocity), read fresh on every call so admin edits apply at once. */
    CustomerTierSnapshot loadTier(UUID customerId);

    /** Sum of the customer's payment totals (bill + fee) since the given time, counting only active payments. */
    Money totalSpentSince(UUID customerId, Instant since);

    /** How many payments (any state) the customer has created since the given time. */
    long countPaymentsSince(UUID customerId, Instant since);

    /** Temporarily blocks the customer's account because of the velocity rule. */
    void blockForVelocity(UUID customerId, String reason);

    /** Records that the customer tried to exceed the daily limit (feeds the automatic upgrade rule). */
    void recordDailyLimitBreach(UUID customerId);

    /** Locks the customer's profile row until the transaction ends, so concurrent payments are checked one at a time. */
    void lockCustomer(UUID customerId);
}
