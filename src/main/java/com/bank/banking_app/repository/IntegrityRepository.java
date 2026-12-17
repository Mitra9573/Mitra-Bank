package com.bank.banking_app.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class IntegrityRepository {

    private final JdbcTemplate jdbcTemplate;

    public IntegrityRepository(
            JdbcTemplate jdbcTemplate) {

        this.jdbcTemplate = jdbcTemplate;
    }

    // ==========================================
    // 1. VERIFY NEGATIVE ACCOUNT BALANCES
    // ==========================================

    public long countNegativeBalances() {

        String sql = """
            SELECT COUNT(*)
            FROM accounts
            WHERE balance < 0
            """;

        return executeCount(sql);
    }

    // ==========================================
    // 2. VERIFY LEDGER ENTRIES
    // ==========================================

    public long countInvalidLedgerTransactions() {

        String sql = """
            SELECT COUNT(*)
            FROM (
                SELECT t.transaction_id
                FROM transactions t

                LEFT JOIN ledger_entries l
                    ON t.transaction_id =
                       l.transaction_id

                WHERE t.status = 'SUCCESS'
                  AND t.transaction_type =
                      'FUND_TRANSFER'

                GROUP BY
                    t.transaction_id,
                    t.from_account,
                    t.to_account,
                    t.amount

                HAVING COUNT(l.ledger_entry_id) <> 2

                OR COUNT(*) FILTER (
                    WHERE l.entry_type = 'DEBIT'
                      AND l.account_id = t.from_account
                      AND l.amount = t.amount
                ) <> 1

                OR COUNT(*) FILTER (
                    WHERE l.entry_type = 'CREDIT'
                      AND l.account_id = t.to_account
                      AND l.amount = t.amount
                ) <> 1

            ) invalid_transactions
            """;

        return executeCount(sql);
    }

    // ==========================================
    // 3. VERIFY TRANSACTION DATA
    // ==========================================

    public long countInvalidTransactions() {

        String sql = """
            SELECT COUNT(*)
            FROM transactions
            WHERE amount IS NULL
               OR amount <= 0
               OR from_account = to_account
               OR from_account IS NULL
               OR to_account IS NULL
               OR status IS NULL
               OR status NOT IN (
                   'PENDING',
                   'SUCCESS',
                   'FAILED',
                   'REVERSED'
               )
            """;

        return executeCount(sql);
    }

    // ==========================================
    // 4. VERIFY COMPLETED IDEMPOTENCY RECORDS
    // ==========================================

    public long countInvalidIdempotencyRecords() {

        String sql = """
            SELECT COUNT(*)
            FROM idempotency_keys i

            LEFT JOIN transactions t
                ON i.transaction_id =
                   t.transaction_id

            LEFT JOIN accounts a
                ON t.from_account = a.account_id

            WHERE i.status = 'COMPLETED'
              AND (
                   i.transaction_id IS NULL
                   OR i.response IS NULL
                   OR t.transaction_id IS NULL
                   OR t.status IS DISTINCT FROM 'SUCCESS'
                   OR a.customer_id
                      IS DISTINCT FROM i.customer_id
              )
            """;

        return executeCount(sql);
    }

    // ==========================================
    // 5. VERIFY DUPLICATE IDEMPOTENCY KEYS
    // ==========================================

    public long countDuplicateIdempotencyKeys() {

        String sql = """
            SELECT COUNT(*)
            FROM (
                SELECT
                    customer_id,
                    idempotency_key

                FROM idempotency_keys

                GROUP BY
                    customer_id,
                    idempotency_key

                HAVING COUNT(*) > 1

            ) duplicate_keys
            """;

        return executeCount(sql);
    }

    // ==========================================
    // 6. VERIFY STALE PROCESSING REQUESTS
    // ==========================================

    public long countStaleProcessingRequests() {

        String sql = """
            SELECT COUNT(*)
            FROM idempotency_keys

            WHERE status = 'PROCESSING'
              AND created_at <
                  CURRENT_TIMESTAMP
                  - INTERVAL '15 minutes'
            """;

        return executeCount(sql);
    }

    // ==========================================
    // 7. VERIFY RECONCILIATION BATCH TOTALS
    // ==========================================

    public long countInvalidReconciliationBatches() {

        String sql = """
            SELECT COUNT(*)
            FROM (
                SELECT b.batch_id

                FROM reconciliation_batches b

                LEFT JOIN reconciliation_items i
                    ON b.batch_id = i.batch_id

                WHERE b.status = 'COMPLETED'

                GROUP BY
                    b.batch_id,
                    b.total_records,
                    b.matched_records,
                    b.unmatched_records

                HAVING b.total_records
                    IS DISTINCT FROM
                    COUNT(i.reconciliation_item_id)

                OR b.matched_records
                    IS DISTINCT FROM
                    COUNT(*) FILTER (
                        WHERE i.status = 'MATCHED'
                    )

                OR b.unmatched_records
                    IS DISTINCT FROM
                    COUNT(*) FILTER (
                        WHERE i.status IN (
                            'MISMATCH',
                            'MISSING_INTERNAL',
                            'MISSING_EXTERNAL'
                        )
                    )

                OR COUNT(*) FILTER (
                    WHERE i.reconciliation_item_id
                          IS NOT NULL
                      AND (
                          i.status IS NULL
                          OR i.status NOT IN (
                              'MATCHED',
                              'MISMATCH',
                              'MISSING_INTERNAL',
                              'MISSING_EXTERNAL'
                          )
                      )
                ) > 0

            ) invalid_batches
            """;

        return executeCount(sql);
    }

    // ==========================================
    // COMMON COUNT METHOD
    // ==========================================

    private long executeCount(String sql) {

        Long result = jdbcTemplate.queryForObject(
            sql,
            Long.class
        );

        if (result == null) {

            throw new IllegalStateException(
                "Integrity verification returned no count"
            );
        }

        return result;
    }
}
