package com.bank.banking_app.notification;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.bank.banking_app.security.CurrentUserService;

@Service
public class PushRegistrationService {
    private final JdbcTemplate jdbc;
    private final CurrentUserService users;
    private final boolean enabled;

    public PushRegistrationService(JdbcTemplate jdbc, CurrentUserService users,
            @Value("${app.notifications.enabled:false}") boolean notifications,
            @Value("${app.notifications.push-enabled:false}") boolean push,
            @Value("${app.notifications.mode:mock}") String mode) {
        this.jdbc = jdbc;
        this.users = users;
        this.enabled = notifications && push && "real".equals(mode);
    }

    private long customerId() {
        var c = users.getCurrentCustomer();
        if (!"CUSTOMER".equals(c.getRole()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return c.getCustomerId();
    }

    @Transactional
    public void register(String fid) {
        if (!enabled) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Push notifications are not enabled.");
        long customerId = customerId();
        jdbc.queryForObject("SELECT customer_id FROM public.customers WHERE customer_id=? FOR UPDATE",
                Long.class, customerId);
        // Refresh an existing registration, but never transfer a FID to another account.
        int updated = jdbc.update("""
            UPDATE public.customer_push_registrations SET last_seen_at=clock_timestamp()
            WHERE fid=? AND customer_id=?
            """, fid, customerId);
        if (updated == 1) return;

        jdbc.update("""
            DELETE FROM public.customer_push_registrations
            WHERE customer_id=? AND last_seen_at < now()-interval '30 days'
            """, customerId);
        Long count = jdbc.queryForObject("""
            SELECT count(*) FROM public.customer_push_registrations WHERE customer_id=?
            """, Long.class, customerId);
        if (count != null && count >= 5)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Device limit reached; disable an old registration.");

        int quota = jdbc.update("""
            INSERT INTO public.customer_push_enrollment_limits AS q(customer_id,day_utc,enrollment_count)
            VALUES (?,(now() AT TIME ZONE 'UTC')::date,1)
            ON CONFLICT (customer_id,day_utc) DO UPDATE SET enrollment_count=q.enrollment_count+1
            WHERE q.enrollment_count<10
            """, customerId);
        if (quota != 1)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Daily new device enrollment limit reached.");

        UUID id = UUID.randomUUID();
        int inserted = jdbc.update("""
            INSERT INTO public.customer_push_registrations(registration_id,customer_id,fid)
            VALUES (?,?,?) ON CONFLICT (fid) DO NOTHING
            """, id, customerId, fid);
        if (inserted != 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This browser installation is already enrolled. Rotate it before enrolling.");
        jdbc.update("""
            INSERT INTO public.customer_push_deliveries(registration_id,event_key,event_type)
            VALUES (?,?,'ENROLLED')
            """, id, "enroll:" + id);
    }

    /** Explicit per-device opt-in; no default disclosure of balances. */
    @Transactional
    public void updateDetails(String fid, boolean enabled) {
        if (enabled && !this.enabled)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Push notifications are not enabled.");
        int updated = jdbc.update("""
            UPDATE public.customer_push_registrations
            SET details_enabled_at=CASE WHEN ? THEN
                COALESCE(details_enabled_at, clock_timestamp()) ELSE NULL END
            WHERE customer_id=? AND fid=?
            """, enabled, customerId(), fid);
        if (updated != 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No active enrollment for this browser.");
    }

    @Transactional
    public void unregister(String fid) {
        jdbc.update("""
            DELETE FROM public.customer_push_registrations WHERE fid=? AND customer_id=?
            """, fid, customerId());
    }

    @Transactional
    public void unregisterAll() {
        jdbc.update("DELETE FROM public.customer_push_registrations WHERE customer_id=?", customerId());
    }
}
