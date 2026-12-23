package com.bank.banking_app.notification;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
@ConditionalOnProperty(name = "app.notifications.transport", havingValue = "database")
public class DatabaseNotificationDispatcher {

    private final JdbcTemplate jdbc;

    private final boolean emailEnabled;

    private final boolean smsEnabled;

    public DatabaseNotificationDispatcher(
            JdbcTemplate jdbc,

            @Value("${app.notifications.email-enabled:true}") boolean emailEnabled,

            @Value("${app.notifications.sms-enabled:false}") boolean smsEnabled) {

        this.jdbc = jdbc;
        this.emailEnabled = emailEnabled;
        this.smsEnabled = smsEnabled;
    }

    @Scheduled(fixedDelay = 2000, initialDelay = 3000)
    @Transactional
    public void dispatch() {

        var events = jdbc.query("""
                SELECT o.event_id
                FROM public.notification_outbox o
                JOIN public.transactions t
                    ON t.transaction_id = o.transaction_id
                WHERE o.published_at IS NULL
                AND t.status = 'SUCCESS'
                ORDER BY o.created_at
                LIMIT 1
                FOR UPDATE OF o SKIP LOCKED
                """,
                (rs, rowNum) -> rs.getObject("event_id", UUID.class));

        if (events.isEmpty()) {
            return;
        }

        UUID eventId = events.getFirst();

        jdbc.update("""
                INSERT INTO public.notification_deliveries (
                    event_id,
                    customer_id,
                    direction,
                    channel
                )
                SELECT
                    o.event_id,
                    recipient.customer_id,
                    recipient.direction,
                    delivery.channel

                FROM public.notification_outbox o

                JOIN public.transactions t
                    ON t.transaction_id = o.transaction_id

                JOIN public.accounts a
                    ON a.account_id = t.from_account

                JOIN public.accounts b
                    ON b.account_id = t.to_account

                CROSS JOIN LATERAL (
                    VALUES
                        (a.customer_id, 'DEBIT'),
                        (b.customer_id, 'CREDIT')
                ) AS recipient(customer_id, direction)

                CROSS JOIN (
                    VALUES
                        ('EMAIL', CAST(? AS boolean)),
                        ('SMS', CAST(? AS boolean))
                ) AS delivery(channel, enabled)

                WHERE o.event_id = ?
                AND t.status = 'SUCCESS'
                AND delivery.enabled

                ON CONFLICT (
                    event_id,
                    direction,
                    channel
                ) DO NOTHING
                """,
                emailEnabled,
                smsEnabled,
                eventId);

        jdbc.update("""
                UPDATE public.notification_outbox
                SET published_at = now()
                WHERE event_id = ?
                """,
                eventId);
    }
}