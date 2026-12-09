package com.paylink.fraud.infrastructure.persistence;

import com.paylink.fraud.domain.port.FraudCheckDataSource;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AccountCompliancePort;
import com.paylink.shared.ports.AccountCompliancePort.CustomerTierSnapshot;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Connects the fraud checks to the rest of the system: blocking, limits and breach counting go through
 * AccountCompliancePort, while payment activity is read with plain SQL from the payments table
 * (it belongs to the payment module, so its JPA entity is not shared).
 */
@Repository
public class JdbcFraudCheckDataSource implements FraudCheckDataSource {

    /** Same states the payment module counts toward the daily limit. */
    private static final String SPENT_SQL = """
            SELECT COALESCE(SUM(total_amount_egp), 0)
            FROM payments
            WHERE customer_id = ?
              AND occurred_at >= ?
              AND state IN ('FUNDS_HELD', 'SENT_TO_BILLER', 'COMPLETED', 'UNKNOWN')
            """;

    private static final String COUNT_SQL = """
            SELECT COUNT(*) FROM payments WHERE customer_id = ? AND occurred_at >= ?
            """;

    private static final String LOCK_SQL = """
            SELECT customer_id FROM customer_profiles WHERE customer_id = ? FOR UPDATE
            """;

    private final AccountCompliancePort compliancePort;
    private final JdbcTemplate jdbcTemplate;

    public JdbcFraudCheckDataSource(AccountCompliancePort compliancePort, JdbcTemplate jdbcTemplate) {
        this.compliancePort = compliancePort;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean isUserBlocked(UUID userId) {
        return compliancePort.isUserBlocked(userId);
    }

    @Override
    public CustomerTierSnapshot loadTier(UUID customerId) {
        return compliancePort.getCustomerTierSnapshot(customerId);
    }

    @Override
    public Money totalSpentSince(UUID customerId, Instant since) {
        List<BigDecimal> rows = jdbcTemplate.query(
                SPENT_SQL, (rs, rowNum) -> rs.getBigDecimal(1), customerId, Timestamp.from(since));
        return Money.ofEgp(rows.isEmpty() || rows.get(0) == null ? BigDecimal.ZERO : rows.get(0));
    }

    @Override
    public long countPaymentsSince(UUID customerId, Instant since) {
        List<Long> rows = jdbcTemplate.query(
                COUNT_SQL, (rs, rowNum) -> rs.getLong(1), customerId, Timestamp.from(since));
        return rows.isEmpty() ? 0L : rows.get(0);
    }

    @Override
    public void blockForVelocity(UUID customerId, String reason) {
        compliancePort.applyTemporaryVelocityBlock(customerId, reason);
    }

    @Override
    public void recordDailyLimitBreach(UUID customerId) {
        compliancePort.recordLimitBreachAndEvaluateUpgrade(customerId);
    }

    @Override
    public void lockCustomer(UUID customerId) {
        jdbcTemplate.query(LOCK_SQL, (rs, rowNum) -> rs.getObject(1), customerId);
    }
}
