package com.paylink.reconciliation.infrastructure.persistence;

import com.paylink.reconciliation.application.BillerCatalogReader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only JDBC lookup for billers (owned by catalog module), matching the
 * cross-module read pattern used in pricing, fraud, and notification modules.
 */
@Repository
public class JdbcBillerCatalogReader implements BillerCatalogReader {

    private final JdbcTemplate jdbcTemplate;

    public JdbcBillerCatalogReader(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<BillerInfo> findById(UUID billerId) {
        List<BillerInfo> rows = jdbcTemplate.query(
                "SELECT biller_id, biller_code, name FROM billers WHERE biller_id = ?",
                (rs, rowNum) -> new BillerInfo(
                        rs.getObject("biller_id", UUID.class),
                        rs.getString("biller_code"),
                        rs.getString("name")
                ),
                billerId
        );
        return rows.stream().findFirst();
    }

    @Override
    public Optional<BillerInfo> findByCode(String billerCode) {
        List<BillerInfo> rows = jdbcTemplate.query(
                "SELECT biller_id, biller_code, name FROM billers WHERE UPPER(biller_code) = UPPER(?)",
                (rs, rowNum) -> new BillerInfo(
                        rs.getObject("biller_id", UUID.class),
                        rs.getString("biller_code"),
                        rs.getString("name")
                ),
                billerCode
        );
        return rows.stream().findFirst();
    }
}
