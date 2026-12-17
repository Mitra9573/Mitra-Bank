package com.bank.banking_app.repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.bank.banking_app.dto.FraudAlertResponse;

@Repository
public class FraudRepository {

    private final JdbcTemplate jdbcTemplate;

    public FraudRepository(
            JdbcTemplate jdbcTemplate) {

        this.jdbcTemplate = jdbcTemplate;
    }

    // ==========================================
    // 1. HIGH-VALUE TRANSACTIONS
    // ==========================================

    public int detectHighValueTransactions(
            BigDecimal threshold) {

        String sql = """
            INSERT INTO fraud_alerts (
                customer_id,
                transaction_id,
                alert_type,
                severity,
                description,
                alert_key
            )

            SELECT
                a.customer_id,
                t.transaction_id,
                'HIGH_VALUE_TRANSFER',
                'HIGH',
                'Transfer amount exceeds monitoring threshold',
                'HIGH_VALUE:' || t.transaction_id

            FROM transactions t

            JOIN accounts a
                ON t.from_account = a.account_id

            WHERE t.status = 'SUCCESS'

              AND t.transaction_type = 'FUND_TRANSFER'

              AND t.amount >= ?

              AND t.created_at >=
                  LOCALTIMESTAMP - INTERVAL '24 hours'

            ON CONFLICT (alert_key)
            DO NOTHING
            """;

        return jdbcTemplate.update(
            sql,
            threshold
        );
    }

    // ==========================================
    // 2. FREQUENT TRANSFERS
    // ==========================================

    public int detectFrequentTransfers(
            int threshold,
            int windowMinutes) {

        String sql = """
            INSERT INTO fraud_alerts (
                customer_id,
                transaction_id,
                alert_type,
                severity,
                description,
                alert_key
            )

            SELECT
                a.customer_id,

                MAX(t.transaction_id),

                'FREQUENT_TRANSFERS',

                'MEDIUM',

                'Multiple transfers within monitoring window',

                'FREQUENT:'
                    || a.customer_id
                    || ':'
                    || MAX(t.transaction_id)

            FROM transactions t

            JOIN accounts a
                ON t.from_account = a.account_id

            WHERE t.status = 'SUCCESS'

              AND t.transaction_type = 'FUND_TRANSFER'

              AND t.created_at >=
                  LOCALTIMESTAMP
                  - (? * INTERVAL '1 minute')

            GROUP BY a.customer_id

            HAVING COUNT(*) >= ?

            ON CONFLICT (alert_key)
            DO NOTHING
            """;

        return jdbcTemplate.update(
            sql,
            windowMinutes,
            threshold
        );
    }

    // ==========================================
    // 3. REPEATED LOGIN FAILURES
    // ==========================================

    public int detectRepeatedLoginFailures(
            int threshold,
            int windowMinutes) {

        String sql = """
            INSERT INTO fraud_alerts (
                customer_id,
                transaction_id,
                alert_type,
                severity,
                description,
                alert_key
            )

            SELECT
                customer_id,

                NULL,

                'REPEATED_LOGIN_FAILURE',

                'HIGH',

                'Multiple failed login attempts detected',

                'LOGIN_FAILURE:'
                    || customer_id
                    || ':'
                    || MAX(audit_id)

            FROM audit_logs

            WHERE action = 'LOGIN_FAILED'

              AND customer_id IS NOT NULL

              AND created_at >=
                  LOCALTIMESTAMP
                  - (? * INTERVAL '1 minute')

            GROUP BY customer_id

            HAVING COUNT(*) >= ?

            ON CONFLICT (alert_key)
            DO NOTHING
            """;

        return jdbcTemplate.update(
            sql,
            windowMinutes,
            threshold
        );
    }

    // ==========================================
    // 4. GET FRAUD ALERTS
    // ==========================================

    public List<FraudAlertResponse> findAll(
            int size,
            long offset) {

        String sql = """
            SELECT
                alert_id,
                customer_id,
                transaction_id,
                alert_type,
                severity,
                description,
                status,
                created_at

            FROM fraud_alerts

            ORDER BY alert_id DESC

            LIMIT ? OFFSET ?
            """;

        return jdbcTemplate.query(

            sql,

            (rs, rowNum) -> new FraudAlertResponse(

                rs.getLong("alert_id"),

                rs.getLong("customer_id"),

                rs.getObject(
                    "transaction_id",
                    Long.class
                ),

                rs.getString("alert_type"),

                rs.getString("severity"),

                rs.getString("description"),

                rs.getString("status"),

                rs.getObject(
                    "created_at",
                    OffsetDateTime.class
                )
            ),

            size,
            offset
        );
    }

    // ==========================================
    // 5. MARK ALERT AS REVIEWED
    // DAY 10 PART 5 - NEW METHOD
    // ==========================================

    public int markAsReviewed(Long alertId) {

        String sql = """
            UPDATE fraud_alerts

            SET status = 'REVIEWED'

            WHERE alert_id = ?

              AND status = 'OPEN'
            """;

        return jdbcTemplate.update(
            sql,
            alertId
        );
    }

    // ==========================================
    // 6. CHECK WHETHER FRAUD ALERT EXISTS
    // DAY 10 PART 5 - NEW METHOD
    // ==========================================

    public boolean existsById(Long alertId) {

        String sql = """
            SELECT EXISTS (

                SELECT 1

                FROM fraud_alerts

                WHERE alert_id = ?
            )
            """;

        Boolean exists =
            jdbcTemplate.queryForObject(
                sql,
                Boolean.class,
                alertId
            );

        return Boolean.TRUE.equals(exists);
    }
}