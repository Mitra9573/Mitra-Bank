package com.bank.banking_app.repository;

import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.bank.banking_app.dto.IdempotencyRecord;

@Repository
public class IdempotencyRepository {

    private final JdbcTemplate jdbcTemplate;

    public IdempotencyRepository(
            JdbcTemplate jdbcTemplate) {

        this.jdbcTemplate = jdbcTemplate;
    }

    // Reserve an idempotency key atomically
    public int reserveKey(
            Long customerId,
            String key,
            String requestHash) {

        String sql = """
                INSERT INTO idempotency_keys
                (
                    customer_id,
                    idempotency_key,
                    request_hash,
                    status
                )
                VALUES (?, ?, ?, 'PROCESSING')
                ON CONFLICT
                    (customer_id, idempotency_key)
                DO NOTHING
                """;

        return jdbcTemplate.update(
                sql,
                customerId,
                key,
                requestHash);
    }

    // Find an existing request
    public Optional<IdempotencyRecord> findByKey(
            Long customerId,
            String key) {

        String sql = """
                SELECT
                    request_hash,
                    status,
                    response::text AS response
                FROM idempotency_keys
                WHERE customer_id = ?
                AND idempotency_key = ?
                """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new IdempotencyRecord(
                        rs.getString("request_hash"),
                        rs.getString("status"),
                        rs.getString("response")),
                customerId,
                key).stream().findFirst();
    }

    // Complete the idempotency record
    public int completeRequest(
            Long customerId,
            String key,
            Long transactionId,
            String response) {

        String sql = """
                UPDATE idempotency_keys
                SET status = 'COMPLETED',
                    transaction_id = ?,
                    response = CAST(? AS JSONB)
                WHERE customer_id = ?
                AND idempotency_key = ?
                AND status = 'PROCESSING'
                """;

        return jdbcTemplate.update(
                sql,
                transactionId,
                response,
                customerId,
                key);
    }
}
