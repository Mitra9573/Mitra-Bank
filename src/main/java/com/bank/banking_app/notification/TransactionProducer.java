package com.bank.banking_app.notification;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "app.notifications.transport",
    havingValue = "kafka",
    matchIfMissing = true)
public class TransactionProducer {
    public static final String TOPIC = "transaction-success-topic";
    private static final Logger log = LoggerFactory.getLogger(TransactionProducer.class);
    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;

    public TransactionProducer(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka) {
        this.jdbc = jdbc;
        this.kafka = kafka;
    }

    // Runs on a scheduler, independently of the payment transaction.
    @Scheduled(fixedDelay = 2000, initialDelay = 3000)
    @Transactional
    public void publish() {
        var rows = jdbc.query("""
            SELECT event_id FROM public.notification_outbox
            WHERE published_at IS NULL ORDER BY created_at
            LIMIT 1 FOR UPDATE SKIP LOCKED
            """, (rs, n) -> rs.getObject("event_id", UUID.class));
        if (rows.isEmpty()) return;
        UUID id = rows.getFirst();
        try {
            // Kafka contains only an opaque event ID, not contacts, balances, or JWTs.
            kafka.send(TOPIC, id.toString(), id.toString()).get(16, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return;
        } catch (Exception ex) {
            log.warn("Notification outbox publish not confirmed; event will be retried");
            return;
        }
        jdbc.update("UPDATE public.notification_outbox SET published_at = now() WHERE event_id = ?", id);
        // Crash after Kafka ACK but before commit can republish. Consumer deduplicates.
    }
}
