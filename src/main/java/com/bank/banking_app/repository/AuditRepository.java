package com.bank.banking_app.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.bank.banking_app.dto.AuditResponse;

@Repository
public class AuditRepository {

    private final JdbcTemplate jdbcTemplate;

    public AuditRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Insert audit record
    public void saveAudit(

            Long customerId,
            Long transactionId,
            String action,
            String entityType,
            Long entityId,
            String oldValues,
            String newValues) {

        String sql = """
                INSERT INTO audit_logs (
                    customer_id,
                    transaction_id,
                    action,
                    entity_type,
                    entity_id,
                    old_values,
                    new_values
                )
                VALUES (?, ?, ?, ?, ?,
                        CAST(? AS JSONB),
                        CAST(? AS JSONB))
                """;

        jdbcTemplate.update(
                sql,
                customerId,
                transactionId,
                action,
                entityType,
                entityId,
                oldValues,
                newValues
        );
    }

    // Retrieve audit records with pagination
    public List<AuditResponse> findAll(
            int size, long offset) {

        String sql = """
                SELECT audit_id,
                       customer_id,
                       transaction_id,
                       action,
                       entity_type,
                       entity_id,
                       old_values::text AS old_values,
                       new_values::text AS new_values,
                       created_at
                FROM audit_logs
                ORDER BY audit_id DESC
                LIMIT ? OFFSET ?
                """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new AuditResponse(

                        rs.getLong("audit_id"),

                        rs.getObject(
                                "customer_id", Long.class),

                        rs.getObject(
                                "transaction_id", Long.class),

                        rs.getString("action"),

                        rs.getString("entity_type"),

                        rs.getObject(
                                "entity_id", Long.class),

                        rs.getString("old_values"),

                        rs.getString("new_values"),

                        rs.getObject(
                                "created_at",
                                LocalDateTime.class)
                ),
                size,
                offset
        );
    }
}
