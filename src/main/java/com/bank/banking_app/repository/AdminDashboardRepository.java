package com.bank.banking_app.repository;

import java.time.Instant;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.bank.banking_app.dto.AdminDashboardResponse;

@Repository
public class AdminDashboardRepository {

    private final JdbcTemplate jdbcTemplate;

    public AdminDashboardRepository(
            JdbcTemplate jdbcTemplate) {

        this.jdbcTemplate = jdbcTemplate;
    }

    public AdminDashboardResponse getDashboard() {

        String sql = """
            WITH customer_stats AS (

                SELECT

                    COUNT(*) AS total_customers,

                    COUNT(*) FILTER (
                        WHERE status = 'ACTIVE'
                    ) AS active_customers

                FROM customers

                WHERE role = 'CUSTOMER'
            ),

            account_stats AS (

                SELECT

                    COUNT(*) AS total_accounts,

                    COUNT(*) FILTER (
                        WHERE status = 'ACTIVE'
                    ) AS active_accounts,

                    COUNT(*) FILTER (
                        WHERE status = 'BLOCKED'
                    ) AS blocked_accounts,

                    COUNT(*) FILTER (
                        WHERE status = 'CLOSED'
                    ) AS closed_accounts,

                    COALESCE(
                        SUM(balance),
                        0
                    ) AS total_account_balance

                FROM accounts
            ),

            transaction_stats AS (

                SELECT

                    COUNT(*) AS total_transactions,

                    COUNT(*) FILTER (
                        WHERE status = 'SUCCESS'
                    ) AS successful_transactions,

                    COUNT(*) FILTER (
                        WHERE status = 'FAILED'
                    ) AS failed_transactions,

                    COUNT(*) FILTER (
                        WHERE status = 'PENDING'
                    ) AS pending_transactions,

                    COUNT(*) FILTER (
                        WHERE status = 'REVERSED'
                    ) AS reversed_transactions,

                    COUNT(*) FILTER (

                        WHERE status = 'SUCCESS'

                          AND transaction_type =
                              'FUND_TRANSFER'

                          AND created_at >= CURRENT_DATE

                          AND created_at <
                              CURRENT_DATE
                              + INTERVAL '1 day'

                    ) AS today_successful_transfers,

                    COALESCE(

                        SUM(amount) FILTER (

                            WHERE status = 'SUCCESS'

                              AND transaction_type =
                                  'FUND_TRANSFER'

                              AND created_at >= CURRENT_DATE

                              AND created_at <
                                  CURRENT_DATE
                                  + INTERVAL '1 day'
                        ),

                        0

                    ) AS today_transfer_amount

                FROM transactions
            ),

            fraud_stats AS (

                SELECT

                    COUNT(*) FILTER (
                        WHERE status = 'OPEN'
                    ) AS open_fraud_alerts,

                    COUNT(*) FILTER (

                        WHERE status = 'OPEN'

                          AND severity = 'HIGH'

                    ) AS high_severity_open_alerts

                FROM fraud_alerts
            ),

            latest_reconciliation AS (

                SELECT
                    batch_id,
                    unmatched_records

                FROM reconciliation_batches

                WHERE status = 'COMPLETED'

                ORDER BY batch_id DESC

                LIMIT 1
            )

            SELECT

                c.*,

                a.*,

                t.*,

                f.*,

                r.batch_id
                    AS latest_reconciliation_batch_id,

                COALESCE(
                    r.unmatched_records,
                    0
                ) AS latest_reconciliation_unmatched_records

            FROM customer_stats c

            CROSS JOIN account_stats a

            CROSS JOIN transaction_stats t

            CROSS JOIN fraud_stats f

            LEFT JOIN latest_reconciliation r
                ON TRUE
            """;

        AdminDashboardResponse response =
            jdbcTemplate.queryForObject(

                sql,

                (rs, rowNum) ->
                    new AdminDashboardResponse(

                        rs.getLong(
                            "total_customers"
                        ),

                        rs.getLong(
                            "active_customers"
                        ),

                        rs.getLong(
                            "total_accounts"
                        ),

                        rs.getLong(
                            "active_accounts"
                        ),

                        rs.getLong(
                            "blocked_accounts"
                        ),

                        rs.getLong(
                            "closed_accounts"
                        ),

                        rs.getBigDecimal(
                            "total_account_balance"
                        ),

                        rs.getLong(
                            "total_transactions"
                        ),

                        rs.getLong(
                            "successful_transactions"
                        ),

                        rs.getLong(
                            "failed_transactions"
                        ),

                        rs.getLong(
                            "pending_transactions"
                        ),

                        rs.getLong(
                            "reversed_transactions"
                        ),

                        rs.getLong(
                            "today_successful_transfers"
                        ),

                        rs.getBigDecimal(
                            "today_transfer_amount"
                        ),

                        rs.getLong(
                            "open_fraud_alerts"
                        ),

                        rs.getLong(
                            "high_severity_open_alerts"
                        ),

                        rs.getObject(
                            "latest_reconciliation_batch_id",
                            Long.class
                        ),

                        rs.getLong(
                            "latest_reconciliation_unmatched_records"
                        ),

                        Instant.now()
                    )
            );

        if (response == null) {

            throw new IllegalStateException(
                "Unable to generate dashboard"
            );
        }

        return response;
    }
}
