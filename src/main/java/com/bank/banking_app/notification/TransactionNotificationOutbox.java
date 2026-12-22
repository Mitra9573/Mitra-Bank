package com.bank.banking_app.notification;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Capture success inside the existing payment transaction, never send inline. */
@Service
public class TransactionNotificationOutbox {
    private final JdbcTemplate jdbc;
    private final boolean enabled;
    private final String mode;

    public TransactionNotificationOutbox(JdbcTemplate jdbc,
            @Value("${app.notifications.enabled:false}") boolean enabled,
            @Value("${app.notifications.mode:mock}") String mode) {
        this.jdbc = jdbc;
        this.enabled = enabled;
        this.mode = mode;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(Long transactionId) {
        if (!enabled) return;
        jdbc.update("""
            INSERT INTO public.notification_outbox(event_id, transaction_id, capture_mode)
            VALUES (?, ?, ?) ON CONFLICT (transaction_id) DO NOTHING
            """, UUID.randomUUID(), transactionId, mode);
    }
}
