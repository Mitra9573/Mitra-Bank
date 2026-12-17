package com.bank.banking_app.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import com.bank.banking_app.dto.InternalTransactionRecord;
import com.bank.banking_app.dto.ReconciliationBatchResponse;
import com.bank.banking_app.dto.ReconciliationItemResponse;

@Repository
public class ReconciliationRepository {

    private final JdbcTemplate jdbcTemplate;

    public ReconciliationRepository(
            JdbcTemplate jdbcTemplate) {

        this.jdbcTemplate = jdbcTemplate;
    }

    // Retrieve successful internal transactions
    public List<InternalTransactionRecord>
            findInternalTransactions(LocalDate batchDate) {

        String sql = """
            SELECT transaction_id,
                   reference_number,
                   amount
            FROM transactions
            WHERE status = 'SUCCESS'
              AND transaction_type = 'FUND_TRANSFER'
              AND created_at >= ?
              AND created_at < ?
            ORDER BY transaction_id
            """;

        return jdbcTemplate.query(
            sql,
            (rs, rowNum) -> new InternalTransactionRecord(
                rs.getLong("transaction_id"),
                rs.getString("reference_number"),
                rs.getBigDecimal("amount")
            ),
            batchDate.atStartOfDay(),
            batchDate.plusDays(1).atStartOfDay()
        );
    }

    // Create reconciliation batch
    public Long createBatch(
            String batchReference,
            String sourceName,
            LocalDate batchDate) {

        String sql = """
            INSERT INTO reconciliation_batches (
                batch_reference,
                source_name,
                batch_date,
                status,
                total_records,
                matched_records,
                unmatched_records
            )
            VALUES (?, ?, ?, 'PROCESSING', 0, 0, 0)
            RETURNING batch_id
            """;

        return jdbcTemplate.queryForObject(
            sql,
            Long.class,
            batchReference,
            sourceName,
            batchDate
        );
    }

    // Store individual comparison result
    public void saveItem(
            Long batchId,
            Long transactionId,
            String externalReference,
            BigDecimal internalAmount,
            BigDecimal externalAmount,
            String status,
            BigDecimal difference) {

        String sql = """
            INSERT INTO reconciliation_items (
                batch_id,
                transaction_id,
                external_reference,
                internal_amount,
                external_amount,
                status,
                difference
            )
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

        jdbcTemplate.update(
            sql,
            batchId,
            transactionId,
            externalReference,
            internalAmount,
            externalAmount,
            status,
            difference
        );
    }

    // Update batch summary
    public void completeBatch(
            Long batchId,
            int totalRecords,
            int matchedRecords,
            int unmatchedRecords) {

        String sql = """
            UPDATE reconciliation_batches
            SET status = 'COMPLETED',
                total_records = ?,
                matched_records = ?,
                unmatched_records = ?
            WHERE batch_id = ?
              AND status = 'PROCESSING'
            """;

        int updatedRows = jdbcTemplate.update(
            sql,
            totalRecords,
            matchedRecords,
            unmatchedRecords,
            batchId
        );

        if (updatedRows != 1) {
            throw new IllegalStateException(
                "Unable to complete reconciliation batch"
            );
        }
    }

    // Retrieve all batches with pagination
    public List<ReconciliationBatchResponse>
            findAllBatches(int size, long offset) {

        String sql = """
            SELECT *
            FROM reconciliation_batches
            ORDER BY batch_id DESC
            LIMIT ? OFFSET ?
            """;

        return jdbcTemplate.query(
            sql,
            batchRowMapper(),
            size,
            offset
        );
    }

    // Retrieve one batch
    public Optional<ReconciliationBatchResponse>
            findBatchById(Long batchId) {

        String sql = """
            SELECT *
            FROM reconciliation_batches
            WHERE batch_id = ?
            """;

        return jdbcTemplate.query(
            sql,
            batchRowMapper(),
            batchId
        ).stream().findFirst();
    }

    // Retrieve individual reconciliation items
    public List<ReconciliationItemResponse>
            findItemsByBatchId(
                Long batchId,
                int size,
                long offset) {

        String sql = """
            SELECT *
            FROM reconciliation_items
            WHERE batch_id = ?
            ORDER BY reconciliation_item_id
            LIMIT ? OFFSET ?
            """;

        return jdbcTemplate.query(
            sql,
            (rs, rowNum) -> new ReconciliationItemResponse(

                rs.getLong("reconciliation_item_id"),

                rs.getLong("batch_id"),

                rs.getObject(
                    "transaction_id",
                    Long.class
                ),

                rs.getString("external_reference"),

                rs.getBigDecimal("internal_amount"),

                rs.getBigDecimal("external_amount"),

                rs.getString("status"),

                rs.getBigDecimal("difference"),

                rs.getObject(
                    "created_at",
                    LocalDateTime.class
                )
            ),
            batchId,
            size,
            offset
        );
    }

    // Convert database row into response DTO
    private RowMapper<ReconciliationBatchResponse>
            batchRowMapper() {

        return (rs, rowNum) ->
            new ReconciliationBatchResponse(

                rs.getLong("batch_id"),

                rs.getString("batch_reference"),

                rs.getString("source_name"),

                rs.getObject(
                    "batch_date",
                    LocalDate.class
                ),

                rs.getString("status"),

                rs.getInt("total_records"),

                rs.getInt("matched_records"),

                rs.getInt("unmatched_records"),

                rs.getObject(
                    "created_at",
                    LocalDateTime.class
                )
            );
    }
}
