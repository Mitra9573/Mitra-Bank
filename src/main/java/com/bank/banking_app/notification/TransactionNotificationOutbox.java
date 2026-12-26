package com.bank.banking_app.notification;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionNotificationOutbox {

    private final JdbcTemplate jdbc;
    private final boolean enabled;
    private final String mode;

    // Constructor injection
    public TransactionNotificationOutbox(
            JdbcTemplate jdbc,
            @Value("${app.notifications.enabled:false}")
            boolean enabled,
            @Value("${app.notifications.mode:mock}")
            String mode) {

        this.jdbc = jdbc;
        this.enabled = enabled;
        this.mode = mode;
    }

    // Existing method retained for compatibility
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(Long transactionId) {

        if (!enabled) {
            return;
        }

        saveNotification(transactionId, null, null);
    }

    // Capture transaction and post-transfer balances
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(
            Long transactionId,
            BigDecimal debitBalanceAfter,
            BigDecimal creditBalanceAfter) {

        if (!enabled) {
            return;
        }

        Objects.requireNonNull(
                debitBalanceAfter,
                "Debit balance must not be null");

        Objects.requireNonNull(
                creditBalanceAfter,
                "Credit balance must not be null");

        saveNotification(
                transactionId,
                debitBalanceAfter,
                creditBalanceAfter);
    }

    // Store event within the existing payment transaction
    private void saveNotification(
            Long transactionId,
            BigDecimal debitBalanceAfter,
            BigDecimal creditBalanceAfter) {

        jdbc.update("""
                INSERT INTO public.notification_outbox (
                    event_id,
                    transaction_id,
                    capture_mode,
                    debit_balance_after,
                    credit_balance_after
                )
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (transaction_id) DO NOTHING
                """,
                UUID.randomUUID(),
                transactionId,
                mode,
                debitBalanceAfter,
                creditBalanceAfter);
    }
}