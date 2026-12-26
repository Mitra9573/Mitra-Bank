package com.bank.banking_app.notification;

import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
public class NotificationWorker {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final NotificationGateway gateway;
    private final String loginUrl;

    public NotificationWorker(JdbcTemplate jdbc, PlatformTransactionManager manager,
            NotificationGateway gateway,
            @Value("${FRONTEND_URL:http://localhost:5173}") String frontendUrl) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(manager);
        this.gateway = gateway;
        this.loginUrl = TransactionNotificationContent.loginUrl(frontendUrl);
    }

    private record Job(long id, String channel, String direction, String captureMode, String destination,
            BigDecimal amount, String reference, BigDecimal balanceAfter, int attempts) {
    }

    @Scheduled(fixedDelay = 1000, initialDelay = 4000)
    public void process() {
        // Lost workers are marked UNKNOWN. Do not automatically resend a possibly
        // accepted SMS.
        jdbc.update("""
                UPDATE public.notification_deliveries SET status='UNKNOWN',
                last_result='WORKER_INTERRUPTED', updated_at=now()
                WHERE status='IN_FLIGHT' AND claimed_at < now() - interval '5 minutes'
                """);
        // Claim commits BEFORE sending. No external HTTP call holds the DB transaction
        // open.
        Job job = tx.execute(s -> {
            var ids = jdbc.query("""
                    SELECT delivery_id FROM public.notification_deliveries
                    WHERE status='PENDING' AND next_attempt_at <= now()
                    ORDER BY next_attempt_at, delivery_id LIMIT 1 FOR UPDATE SKIP LOCKED
                    """, (rs, n) -> rs.getLong(1));
            if (ids.isEmpty())
                return null;
            long id = ids.getFirst();
            jdbc.update("""
                    UPDATE public.notification_deliveries
                    SET status='IN_FLIGHT', attempts=attempts+1, claimed_at=now(), updated_at=now()
                    WHERE delivery_id=?
                    """, id);
            return jdbc.queryForObject("""
                    SELECT d.delivery_id, d.channel, d.direction, d.attempts,
                        t.amount, t.reference_number, o.capture_mode,
                        CASE d.direction
                            WHEN 'DEBIT' THEN o.debit_balance_after
                            WHEN 'CREDIT' THEN o.credit_balance_after
                            ELSE NULL
                        END AS balance_after,
                        CASE WHEN c.status='ACTIVE' THEN v.destination ELSE NULL END AS destination
                    FROM public.notification_deliveries d
                    JOIN public.notification_outbox o ON o.event_id=d.event_id
                    JOIN public.transactions t ON t.transaction_id=o.transaction_id
                    JOIN public.customers c ON c.customer_id=d.customer_id
                    LEFT JOIN public.notification_verified_contacts v ON v.customer_id=c.customer_id
                        AND v.channel=d.channel AND v.destination=CASE
                            WHEN d.channel='EMAIL' THEN lower(btrim(c.email)) ELSE c.phone END
                    WHERE d.delivery_id=?
                    """, (rs, n) -> new Job(rs.getLong("delivery_id"), rs.getString("channel"),
                    rs.getString("direction"), rs.getString("capture_mode"), rs.getString("destination"),
                    rs.getBigDecimal("amount"), rs.getString("reference_number"),
                    rs.getBigDecimal("balance_after"), rs.getInt("attempts")), id);
        });
        if (job == null)
            return;
        NotificationGateway.Result result;
        if (job.destination() == null || job.destination().isBlank()) {
            result = new NotificationGateway.Result("SKIPPED", "CONTACT_NOT_VERIFIED", null);
        } else if ("EMAIL".equals(job.channel())) {
            var content = TransactionNotificationContent.build(
                    job.direction(), job.amount(), job.reference(), job.balanceAfter(), loginUrl);
            result = gateway.send(job.captureMode(), job.channel(), job.destination(),
                    content.subject(), content.text(), content.html());
        } else {
            // Keep the existing SMS content; detailed balances are only for verified email.
            String text = "Mitra Bank: INR " + job.amount().toPlainString()
                    + ("DEBIT".equals(job.direction()) ? " debited. Ref: " : " credited. Ref: ")
                    + job.reference() + ". Log in to view.";
            result = gateway.send(job.captureMode(), job.channel(), job.destination(),
                    "Mitra Bank - " + job.direction() + " notification", text);
        }
        String status = result.status();
        if (status.equals("PENDING") && job.attempts() >= 5)
            status = "FAILED";
        int waitSeconds = Math.min(300, 15 * (1 << Math.min(job.attempts(), 4)));
        jdbc.update("""
                UPDATE public.notification_deliveries SET status=?, last_result=?, provider_id=?,
                    next_attempt_at=now() + (? * interval '1 second'), updated_at=now()
                WHERE delivery_id=? AND status='IN_FLIGHT'
                """, status, result.code(), result.providerId(), waitSeconds, job.id());
    }
}
