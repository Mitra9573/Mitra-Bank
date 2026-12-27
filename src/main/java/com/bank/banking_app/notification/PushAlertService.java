package com.bank.banking_app.notification;

import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Best-effort enqueue only after a known transaction outcome; no provider calls
 * here.
 */
@Service
public class PushAlertService {
    private static final Logger log = LoggerFactory.getLogger(PushAlertService.class);
    private final JdbcTemplate jdbc;
    private final TransactionTemplate newTx;
    private final boolean enabled;

    public PushAlertService(JdbcTemplate jdbc, PlatformTransactionManager manager,
            @Value("${app.notifications.enabled:false}") boolean notifications,
            @Value("${app.notifications.push-enabled:false}") boolean push,
            @Value("${app.notifications.mode:mock}") String mode) {
        this.jdbc = jdbc;
        this.enabled = notifications && push && "real".equals(mode);
        this.newTx = new TransactionTemplate(manager);
        newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        newTx.setTimeout(5);
    }

    public void afterPasswordChanged(long customerId) {
        afterOutcome(customerId, "PASSWORD_CHANGED",
                () -> "password:" + UUID.randomUUID(), TransactionSynchronization.STATUS_COMMITTED);
    }

    public void afterDeclinedTransfer(long customerId) {
        // At most one confirmed-decline alert per five-minute bucket per
        // customer/device.
        afterOutcome(customerId, "TRANSFER_DECLINED",
                () -> "declined:" + customerId + ":" + (System.currentTimeMillis() / 300_000),
                TransactionSynchronization.STATUS_ROLLED_BACK);
    }

    private void afterOutcome(long customerId, String kind, Supplier<String> key, int expected) {
        if (!enabled || !TransactionSynchronizationManager.isSynchronizationActive()
                || !TransactionSynchronizationManager.isActualTransactionActive())
            return;
        try {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != expected)
                        return;
                    try {
                        newTx.executeWithoutResult(s -> {
                            jdbc.execute("SET LOCAL lock_timeout = '2s'");
                            jdbc.update("""
                                    INSERT INTO public.customer_push_deliveries
                                      (registration_id, event_key, event_type)
                                    SELECT r.registration_id, ?, ?
                                    FROM public.customer_push_registrations r
                                    JOIN public.customers c ON c.customer_id=r.customer_id
                                    WHERE r.customer_id=? AND c.status='ACTIVE'
                                      AND c.role='CUSTOMER'
                                      AND r.last_seen_at > now()-interval '30 days'
                                    ON CONFLICT (registration_id,event_key) DO NOTHING
                                    """, key.get(), kind, customerId);
                        });
                    } catch (RuntimeException ex) {
                        log.warn("Push outcome enqueue failed: type={}, error={}", kind,
                                ex.getClass().getSimpleName());
                    }
                }
            });
        } catch (RuntimeException ex) {
            log.warn("Could not register push outcome callback: {}", ex.getClass().getSimpleName());
        }
    }
}
