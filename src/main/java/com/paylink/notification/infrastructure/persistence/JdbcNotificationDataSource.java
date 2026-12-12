package com.paylink.notification.infrastructure.persistence;

import com.paylink.notification.domain.port.NotificationDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only SQL on the users, payments and services tables. They belong to other modules,
 * so their JPA entities are not shared.
 */
@Repository
public class JdbcNotificationDataSource implements NotificationDataSource {

    private final JdbcTemplate jdbcTemplate;

    public JdbcNotificationDataSource(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<RecipientContacts> findContacts(UUID userId) {
        List<RecipientContacts> rows = jdbcTemplate.query(
                "SELECT phone_number, email FROM users WHERE user_id = ?",
                (rs, rowNum) -> new RecipientContacts(rs.getString("phone_number"), rs.getString("email")),
                userId
        );
        return rows.stream().findFirst();
    }

    @Override
    public Optional<String> findServiceName(UUID paymentId) {
        List<String> rows = jdbcTemplate.query(
                """
                SELECT s.name FROM payments p
                JOIN services s ON s.service_id = p.service_id
                WHERE p.payment_id = ?
                """,
                (rs, rowNum) -> rs.getString("name"),
                paymentId
        );
        return rows.stream().findFirst();
    }
}
