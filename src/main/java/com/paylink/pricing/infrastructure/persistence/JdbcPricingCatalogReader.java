package com.paylink.pricing.infrastructure.persistence;

import com.paylink.pricing.application.PricingCatalogReader;
import com.paylink.pricing.domain.model.FeeModelType;
import com.paylink.pricing.domain.model.FeeTier;
import com.paylink.pricing.domain.model.ServiceFeeConfig;
import com.paylink.shared.domain.vo.Money;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Read-only access to the services, fee_tiers and system_limit_configs tables.
 * Those tables belong to other modules (catalog, account), so we read them with plain SQL
 * instead of sharing their JPA entities.
 */
@Repository
public class JdbcPricingCatalogReader implements PricingCatalogReader {

    private static final String SERVICE_SQL = """
            SELECT fee_model_type, base_fee_value, min_fee_egp
            FROM services
            WHERE service_id = ? AND biller_id = ? AND is_active = TRUE
            """;

    private static final String TIERS_SQL = """
            SELECT up_to_amount_egp, fee_amount_egp
            FROM fee_tiers
            WHERE service_id = ?
            ORDER BY up_to_amount_egp
            """;

    /** ASSUMPTION: BASIC and VERIFIED rows hold the same rate (0.4000 in the seed), so BASIC is used. */
    private static final String COMMISSION_SQL = """
            SELECT agent_commission_rate FROM system_limit_configs WHERE tier = 'BASIC'
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcPricingCatalogReader(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public ServiceFeeConfig loadServiceFeeConfig(UUID billerId, UUID serviceId) {
        List<ServiceFeeConfig> rows = jdbcTemplate.query(
                SERVICE_SQL,
                (rs, rowNum) -> new ServiceFeeConfig(
                        FeeModelType.valueOf(rs.getString("fee_model_type")),
                        rs.getBigDecimal("base_fee_value"),
                        Money.ofEgp(rs.getBigDecimal("min_fee_egp")),
                        List.of()
                ),
                serviceId, billerId
        );
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Active service not found for biller: " + serviceId);
        }
        ServiceFeeConfig base = rows.get(0);
        if (base.modelType() != FeeModelType.TIERED) {
            return base;
        }

        List<FeeTier> tiers = jdbcTemplate.query(
                TIERS_SQL,
                (rs, rowNum) -> new FeeTier(
                        Money.ofEgp(rs.getBigDecimal("up_to_amount_egp")),
                        Money.ofEgp(rs.getBigDecimal("fee_amount_egp"))
                ),
                serviceId
        );
        return new ServiceFeeConfig(base.modelType(), base.baseFeeValue(), base.minFee(), tiers);
    }

    @Override
    public BigDecimal loadAgentCommissionRate() {
        List<BigDecimal> rows = jdbcTemplate.query(
                COMMISSION_SQL,
                (rs, rowNum) -> rs.getBigDecimal("agent_commission_rate")
        );
        if (rows.isEmpty()) {
            throw new IllegalStateException("Agent commission rate is not configured");
        }
        return rows.get(0);
    }
}
