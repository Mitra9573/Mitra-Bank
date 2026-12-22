package com.bank.banking_app.notification;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
public class NotificationConsumer {
    private final JdbcTemplate jdbc;
    private final boolean email;
    private final boolean sms;
    public NotificationConsumer(JdbcTemplate jdbc,
            @Value("${app.notifications.email-enabled:true}") boolean email,
            @Value("${app.notifications.sms-enabled:true}") boolean sms) {
        this.jdbc = jdbc;
        this.email = email;
        this.sms = sms;
    }

    @KafkaListener(topics = TransactionProducer.TOPIC, groupId = "mitra-notification-v1")
    @Transactional
    public void receive(String event) {
        UUID id = UUID.fromString(event);
        Boolean exists = jdbc.queryForObject("""
            SELECT EXISTS (SELECT 1 FROM public.notification_outbox o
            JOIN public.transactions t ON t.transaction_id=o.transaction_id
            WHERE o.event_id=? AND t.status='SUCCESS')
            """, Boolean.class, id);
        if (!Boolean.TRUE.equals(exists)) throw new IllegalStateException("Unknown notification event");
        // Durable jobs for debit and credit, independently for each channel.
        jdbc.update("""
            INSERT INTO public.notification_deliveries(event_id, customer_id, direction, channel)
            SELECT o.event_id, recipient.customer_id, recipient.direction, delivery.channel
            FROM public.notification_outbox o
            JOIN public.transactions t ON t.transaction_id=o.transaction_id
            JOIN public.accounts a ON a.account_id=t.from_account
            JOIN public.accounts b ON b.account_id=t.to_account
            CROSS JOIN LATERAL (VALUES (a.customer_id, 'DEBIT'), (b.customer_id, 'CREDIT'))
                AS recipient(customer_id, direction)
            CROSS JOIN (VALUES ('EMAIL', CAST(? AS boolean)), ('SMS', CAST(? AS boolean)))
                AS delivery(channel, enabled)
            WHERE o.event_id=? AND t.status='SUCCESS' AND delivery.enabled
            ON CONFLICT (event_id, direction, channel) DO NOTHING
            """, email, sms, id);
        // Commit DB inserts before acknowledging. A replay cannot create new jobs.
    }
}
