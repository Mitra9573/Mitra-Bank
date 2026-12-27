package com.bank.banking_app.notification;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Independent of existing EMAIL/SMS dispatch and financial writes. */
@Component
@ConditionalOnProperty(name={"app.notifications.enabled","app.notifications.push-enabled"},havingValue="true")
public class PushNotificationWorker {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final FirebasePushGateway gateway;
    private final boolean real;

    public PushNotificationWorker(JdbcTemplate jdbc, PlatformTransactionManager manager,
            FirebasePushGateway gateway, @Value("${app.notifications.mode:mock}") String mode) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(manager);
        this.gateway = gateway;
        this.real = "real".equals(mode);
    }

    @Scheduled(fixedDelay=2000, initialDelay=5000)
    public void dispatchTransfers() {
        if (!real) return;
        tx.executeWithoutResult(s -> {
            var events = jdbc.query("""
                SELECT o.event_id FROM public.notification_outbox o
                JOIN public.transactions t ON t.transaction_id=o.transaction_id
                WHERE o.push_dispatched_at IS NULL AND o.capture_mode='real'
                  AND t.status='SUCCESS'
                  AND o.created_at > now()-interval '24 hours'
                ORDER BY o.created_at LIMIT 10 FOR UPDATE OF o SKIP LOCKED
                """, (rs,n) -> rs.getObject(1,UUID.class));
            for (UUID id : events) {
                jdbc.update("""
                    INSERT INTO public.customer_push_deliveries(registration_id,event_key,event_type)
                    SELECT r.registration_id,
                        'transfer:' || o.event_id::text || ':' || recipient.kind,
                        recipient.kind
                    FROM public.notification_outbox o
                    JOIN public.transactions t ON t.transaction_id=o.transaction_id
                    JOIN public.accounts a ON a.account_id=t.from_account
                    JOIN public.accounts b ON b.account_id=t.to_account
                    CROSS JOIN LATERAL (VALUES
                        (a.customer_id,'TRANSFER_DEBIT'),
                        (b.customer_id,'TRANSFER_CREDIT')
                    ) recipient(customer_id,kind)
                    JOIN public.customer_push_registrations r ON r.customer_id=recipient.customer_id
                    JOIN public.customers c ON c.customer_id=r.customer_id
                    WHERE o.event_id=? AND t.status='SUCCESS'
                      AND c.status='ACTIVE' AND c.role='CUSTOMER'
                      AND r.enrolled_at <= o.created_at
                      AND r.last_seen_at > now()-interval '30 days'
                    ON CONFLICT (registration_id,event_key) DO NOTHING
                    """, id);
                jdbc.update("""
                    UPDATE public.notification_outbox
                    SET push_dispatched_at=clock_timestamp() WHERE event_id=?
                    """, id);
            }
        });
    }

    private record Job(long id, UUID registrationId, String fid, String eventType) {}

    @Scheduled(fixedDelay=1000, initialDelay=6000)
    public void sendPending() {
        if (!real) return;
        jdbc.update("""
            UPDATE public.customer_push_deliveries SET status='UNKNOWN',
                last_result='WORKER_INTERRUPTED',updated_at=clock_timestamp()
            WHERE status='IN_FLIGHT' AND claimed_at < now()-interval '5 minutes'
            """);
        jdbc.update("""
            UPDATE public.customer_push_deliveries SET status='SKIPPED',
                last_result='EXPIRED',updated_at=clock_timestamp()
            WHERE status='PENDING' AND created_at < now()-interval '24 hours'
            """);
        Job job = tx.execute(s -> {
            var rows = jdbc.query("""
                SELECT d.delivery_id,d.registration_id,d.event_type,
                    CASE WHEN c.status='ACTIVE' AND c.role='CUSTOMER'
                         AND r.last_seen_at>now()-interval '30 days'
                        THEN r.fid ELSE NULL END AS fid
                FROM public.customer_push_deliveries d
                JOIN public.customer_push_registrations r ON r.registration_id=d.registration_id
                JOIN public.customers c ON c.customer_id=r.customer_id
                WHERE d.status='PENDING' ORDER BY d.delivery_id LIMIT 1
                FOR UPDATE OF d SKIP LOCKED
                """, (rs,n) -> new Job(rs.getLong("delivery_id"),
                        rs.getObject("registration_id", UUID.class),rs.getString("fid"),
                        rs.getString("event_type")));
            if (rows.isEmpty()) return null;
            Job j = rows.getFirst();
            jdbc.update("""
                UPDATE public.customer_push_deliveries
                SET status='IN_FLIGHT',claimed_at=clock_timestamp(),updated_at=clock_timestamp()
                WHERE delivery_id=?
                """, j.id());
            return j;
        });
        if (job == null) return;
        // Recheck enrollment after claiming. Revocation can still race an already in-flight
        // provider request, so the notification payload intentionally contains no private data.
        boolean active = job.fid() != null && Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT EXISTS (SELECT 1 FROM public.customer_push_registrations r
            JOIN public.customers c ON c.customer_id=r.customer_id
            WHERE r.registration_id=? AND r.fid=? AND c.status='ACTIVE' AND c.role='CUSTOMER'
            AND r.last_seen_at>now()-interval '30 days')
            """, Boolean.class, job.registrationId(), job.fid()));
        FirebasePushGateway.Result result = active ? gateway.send(job.fid(),job.eventType())
                : new FirebasePushGateway.Result("SKIPPED","NO_ACTIVE_REGISTRATION",false);
        jdbc.update("""
            UPDATE public.customer_push_deliveries SET status=?,last_result=?,updated_at=clock_timestamp()
            WHERE delivery_id=? AND status='IN_FLIGHT'
            """,result.status(),result.code(),job.id());
        if (result.unregistered()) {
            // Deleting the invalid installation also deletes its delivery rows.
            jdbc.update("DELETE FROM public.customer_push_registrations WHERE registration_id=?",
                    job.registrationId());
        }
    }
}
