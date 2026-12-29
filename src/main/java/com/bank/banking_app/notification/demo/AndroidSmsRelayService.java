package com.bank.banking_app.notification.demo;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@ConditionalOnProperty(name="demo.sms.enabled", havingValue="true")
public class AndroidSmsRelayService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final byte[] key;
    private final boolean selfEnrollment;

    // Serialize enrollment and claims across instances. Only the trusted relay sends SMS.
    private void lockDemoSms() {
        Boolean locked = jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(29640109)", Boolean.class);
        if (!Boolean.TRUE.equals(locked))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "SMS enrollment busy; try again");
    }

    public AndroidSmsRelayService(JdbcTemplate jdbc, @Value("${DEMO_SMS_RELAY_KEY:}") String key,
            @Value("${DEMO_SMS_SELF_ENROLLMENT_ENABLED:false}") boolean selfEnrollment) {
        this.jdbc = jdbc;
        this.key = key.getBytes(StandardCharsets.UTF_8);
        this.selfEnrollment = selfEnrollment;
    }

    public record Job(UUID id, String destination, String body) {}
    public record EnrollmentStatus(String state, boolean canRequest) {}
    private record Tester(String destination, UUID challengeId, byte[] challengeHash,
                          int attempts, boolean live, boolean enabled) {}

    private String eligiblePhone(long customerId) {
        var phones = jdbc.query("""
                SELECT c.phone FROM public.customers c
                WHERE c.customer_id=? AND c.status='ACTIVE' AND c.role='CUSTOMER'
                  AND c.phone ~ '^[+]91[0-9]{10}$'
                  AND EXISTS (
                      SELECT 1 FROM public.notification_verified_contacts v
                      WHERE v.customer_id=c.customer_id AND v.channel='EMAIL'
                        AND v.verified_at IS NOT NULL AND lower(v.destination)=lower(c.email)
                  )
                """, (r,n) -> r.getString(1), customerId);
        return phones.isEmpty() ? null : phones.getFirst();
    }

    private void releaseExpiredSlots() {
        // A pending OTP reserves a slot temporarily. Never remove a live verified enrollment.
        String releasable = """
                (d.approved_until<=now() OR (d.self_enrolled AND d.verified_at IS NULL
                  AND (d.challenge_expires IS NULL OR d.challenge_expires<=now())))
                """;
        jdbc.update("""
                UPDATE public.demo_sms_jobs j
                SET status='CANCELLED', body=NULL, finished_at=now()
                FROM public.demo_sms_testers d
                WHERE j.customer_id=d.customer_id AND j.status='PENDING' AND
                """ + releasable);
        jdbc.update("DELETE FROM public.demo_sms_testers d WHERE " + releasable);
    }

    @Transactional(readOnly=true)
    public EnrollmentStatus status(long customerId) {
        var rows = jdbc.query("""
                SELECT d.verified_at IS NOT NULL AND d.consented_at IS NOT NULL AS enabled,
                       COALESCE(d.challenge_expires>now() AND d.challenge_attempts<5,false) AS pending
                FROM public.demo_sms_testers d JOIN public.customers c USING(customer_id)
                WHERE d.customer_id=? AND d.approved_until>now() AND c.phone=d.destination
                  AND c.status='ACTIVE' AND c.role='CUSTOMER'
                """, (r,n) -> new EnrollmentStatus(r.getBoolean(1) ? "ENABLED" :
                        r.getBoolean(2) ? "CODE_SENT" : "AVAILABLE", !r.getBoolean(1)), customerId);
        if (!rows.isEmpty()) return rows.getFirst();
        boolean eligible = selfEnrollment && eligiblePhone(customerId)!=null;
        return new EnrollmentStatus(eligible ? "AVAILABLE" : "UNAVAILABLE", eligible);
    }

    private void allocate(long customerId, String destination) {
        int inserted = jdbc.update("""
                INSERT INTO public.demo_sms_testers(slot,customer_id,destination,self_enrolled)
                SELECT g.slot::smallint,?,?,true
                FROM generate_series(1,10) AS g(slot)
                WHERE NOT EXISTS(SELECT 1 FROM public.demo_sms_testers d WHERE d.slot=g.slot)
                ORDER BY g.slot LIMIT 1
                ON CONFLICT DO NOTHING
                """, customerId, destination);
        if (inserted != 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Demo SMS enrollment unavailable for this number or all slots are in use");
    }

    private Tester findApproved(long customerId) {
        var rows = jdbc.query("""
                SELECT d.destination, d.challenge_id, d.challenge_hash, d.challenge_attempts,
                       COALESCE(d.challenge_expires > now(), false) AS live,
                       d.verified_at IS NOT NULL AND d.consented_at IS NOT NULL AS enabled
                FROM public.demo_sms_testers d JOIN public.customers c USING(customer_id)
                WHERE d.customer_id=? AND d.approved_until > now() AND c.status='ACTIVE'
                  AND c.role='CUSTOMER' AND c.phone=d.destination
                FOR UPDATE OF d
                """, (r,n) -> new Tester(r.getString(1), r.getObject(2, UUID.class),
                        r.getBytes(3), r.getInt(4), r.getBoolean(5), r.getBoolean(6)), customerId);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private Tester approved(long customerId) {
        Tester tester = findApproved(customerId);
        if (tester == null)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "SMS enrollment unavailable or expired");
        return tester;
    }

    private byte[] hash(UUID id, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(("demo-sms-verification:" + id + ":" + code).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("Cannot verify demo SMS code", e);
        }
    }

    @Transactional
    public void request(long customerId, boolean consent) {
        if (!consent)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Explicit SMS consent required");
        lockDemoSms();
        if (selfEnrollment) releaseExpiredSlots();
        Tester tester = findApproved(customerId);
        if (tester != null && tester.enabled())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "SMS alerts are already enabled");
        String destination = tester == null && selfEnrollment ? eligiblePhone(customerId)
                : tester == null ? null : tester.destination();
        if (destination == null)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "A verified email and eligible registered mobile are required");
        // Bound requests across accounts as well as individual customers and destinations.
        // Cancelled, failed and expired requests still count toward these limits.
        Integer count = jdbc.queryForObject("""
                SELECT count(*)::int FROM public.demo_sms_jobs
                WHERE (customer_id=? OR destination=?) AND kind='VERIFY'
                  AND created_at > now()-interval '24 hours'
                """, Integer.class, customerId, destination);
        Boolean recent = jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM public.demo_sms_jobs
                  WHERE (customer_id=? OR destination=?) AND kind='VERIFY'
                    AND created_at > now()-interval '60 seconds')
                """, Boolean.class, customerId, destination);
        Integer global = jdbc.queryForObject("""
                SELECT count(*)::int FROM public.demo_sms_jobs
                WHERE kind='VERIFY' AND created_at>now()-interval '24 hours'
                """, Integer.class);
        if ((count != null && count >= 3) || Boolean.TRUE.equals(recent)
                || (global != null && global >= 10))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Verification request limit reached");
        if (tester == null) allocate(customerId, destination);
        UUID id = UUID.randomUUID();
        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        jdbc.update("""
                UPDATE public.demo_sms_jobs SET status='CANCELLED',body=NULL,finished_at=now()
                WHERE customer_id=? AND status='PENDING'
                """, customerId);
        jdbc.update("""
                UPDATE public.demo_sms_testers
                SET verified_at=NULL,consented_at=NULL,challenge_id=?,challenge_hash=?,
                    challenge_expires=now()+interval '10 minutes',challenge_attempts=0
                WHERE customer_id=?
                """, id, hash(id, code), customerId);
        jdbc.update("""
                INSERT INTO public.demo_sms_jobs(job_id,customer_id,kind,destination,body,expires_at)
                VALUES (?,?,'VERIFY',?,?,now()+interval '10 minutes')
                """, id, customerId, destination,
                "Mitra Bank DEMO: Your SMS enrollment code is " + code + ". Valid 10 minutes. Do not share.");
    }

    @Transactional
    public boolean confirm(long customerId, String code) {
        lockDemoSms();
        Tester t = approved(customerId);
        if (t.challengeId()==null || t.challengeHash()==null || !t.live() || t.attempts()>=5)
            return false;
        boolean valid = code != null && code.matches("[0-9]{6}") &&
                MessageDigest.isEqual(t.challengeHash(), hash(t.challengeId(),code));
        if (!valid) {
            // Return, not throw: wrong-attempt counter must commit.
            jdbc.update("""
                    UPDATE public.demo_sms_testers SET challenge_attempts=challenge_attempts+1
                    WHERE customer_id=?
                    """, customerId);
            return false;
        }
        jdbc.update("""
                UPDATE public.demo_sms_testers SET verified_at=now(),consented_at=now(),
                    challenge_id=NULL,challenge_hash=NULL,challenge_expires=NULL
                WHERE customer_id=?
                """, customerId);
        jdbc.update("""
                UPDATE public.demo_sms_jobs SET body=NULL,status='CANCELLED',finished_at=now()
                WHERE job_id=? AND status='PENDING'
                """, t.challengeId());
        return true;
    }

    @Transactional
    public void disable(long customerId) {
        lockDemoSms();
        jdbc.update("""
                UPDATE public.demo_sms_testers SET verified_at=NULL,consented_at=NULL,
                    challenge_id=NULL,challenge_hash=NULL,challenge_expires=NULL
                WHERE customer_id=?
                """, customerId);
        jdbc.update("""
                UPDATE public.demo_sms_jobs SET status='CANCELLED',body=NULL,finished_at=now()
                WHERE customer_id=? AND status='PENDING'
                """, customerId);
        jdbc.update("DELETE FROM public.demo_sms_testers WHERE customer_id=? AND self_enrolled", customerId);
    }

    @Transactional
    public Job claim() {
        // Single global claim lock: daily quota and pacing are atomic across pollers.
        Boolean lock = jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(29640109)", Boolean.class);
        if (!Boolean.TRUE.equals(lock)) return null;
        jdbc.update("""
                UPDATE public.demo_sms_jobs SET status='UNKNOWN',finished_at=now(),body=NULL
                WHERE status='CLAIMED' AND claimed_at < now()-interval '5 minutes'
                """);
        jdbc.update("""
                UPDATE public.demo_sms_jobs SET status='CANCELLED',finished_at=now(),body=NULL
                WHERE status='PENDING' AND expires_at<=now()
                """);
        // Never materialize old transfers, mock events, unverified numbers or stale balances.
        // The snapshots were captured inside the successful payment transaction.
        jdbc.update("""
                INSERT INTO public.demo_sms_jobs(job_id,customer_id,event_id,kind,destination,body,expires_at)
                SELECT gen_random_uuid(),d.customer_id,o.event_id,r.direction,d.destination,
                    'Mitra Bank DEMO: Rs. '||t.amount::text||
                    CASE r.direction WHEN 'DEBIT' THEN ' debited. ' ELSE ' credited. ' END||
                    'Available balance: Rs. '||r.balance_after::text||'. Transfer successful.',
                    o.created_at+interval '15 minutes'
                FROM public.notification_outbox o
                JOIN public.transactions t ON t.transaction_id=o.transaction_id
                JOIN public.accounts a ON a.account_id=t.from_account
                JOIN public.accounts b ON b.account_id=t.to_account
                CROSS JOIN LATERAL (VALUES (a.customer_id,'DEBIT',o.debit_balance_after),
                    (b.customer_id,'CREDIT',o.credit_balance_after)) r(customer_id,direction,balance_after)
                JOIN public.demo_sms_testers d ON d.customer_id=r.customer_id
                JOIN public.customers c ON c.customer_id=d.customer_id
                WHERE t.status='SUCCESS' AND o.capture_mode='real' AND t.amount>0
                  AND r.balance_after IS NOT NULL AND o.created_at > now()-interval '15 minutes'
                  AND d.verified_at IS NOT NULL AND d.consented_at IS NOT NULL
                  AND o.created_at >= greatest(d.verified_at,d.consented_at,d.approved_at)
                  AND d.approved_until>now() AND c.phone=d.destination AND c.status='ACTIVE'
                  AND c.role='CUSTOMER'
                ON CONFLICT (event_id,kind) DO NOTHING
                """);
        Integer sent = jdbc.queryForObject("""
                SELECT count(*)::int FROM public.demo_sms_jobs WHERE claimed_at>now()-interval '24 hours'
                """, Integer.class);
        Boolean recent = jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM public.demo_sms_jobs WHERE claimed_at>now()-interval '5 seconds')
                """, Boolean.class);
        if (sent != null && sent >= 30 || Boolean.TRUE.equals(recent)) return null;
        var jobs = jdbc.query("""
                SELECT j.job_id,j.destination,j.body
                FROM public.demo_sms_jobs j
                JOIN public.demo_sms_testers d ON d.customer_id=j.customer_id
                JOIN public.customers c ON c.customer_id=j.customer_id
                LEFT JOIN public.notification_outbox o ON o.event_id=j.event_id
                WHERE j.status='PENDING' AND j.expires_at>now() AND j.body IS NOT NULL
                  AND d.approved_until>now() AND c.status='ACTIVE' AND c.role='CUSTOMER'
                  AND j.destination=d.destination AND c.phone=d.destination
                  AND ((j.kind='VERIFY' AND d.challenge_id=j.job_id AND d.challenge_expires>now())
                    OR (j.kind IN ('DEBIT','CREDIT') AND d.verified_at IS NOT NULL AND d.consented_at IS NOT NULL
                      AND o.created_at>=greatest(d.verified_at,d.consented_at,d.approved_at)))
                ORDER BY CASE WHEN j.kind='VERIFY' THEN 0 ELSE 1 END,j.created_at
                LIMIT 1 FOR UPDATE OF j,d SKIP LOCKED
                """, (r,n) -> new Job(r.getObject(1,UUID.class),r.getString(2),r.getString(3)));
        if (jobs.isEmpty()) return null;
        Job job=jobs.getFirst();
        // Commit before returning. No automatic resend if the response is lost.
        jdbc.update("""
                UPDATE public.demo_sms_jobs SET status='CLAIMED',claimed_at=now(),body=NULL
                WHERE job_id=? AND status='PENDING'
                """, job.id());
        return job;
    }

    @Transactional
    public void result(UUID id, String state, String providerId) {
        if (id==null || state==null || !java.util.Set.of("SENT","DELIVERED","FAILED","UNKNOWN").contains(state)
                || (providerId!=null && !providerId.matches("[A-Za-z0-9_-]{1,128}")))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid SMS result");
        // Idempotent: never turn a terminal result into another send.
        jdbc.update("""
                UPDATE public.demo_sms_jobs SET status=?,provider_id=?,finished_at=now(),body=NULL
                WHERE job_id=? AND status='CLAIMED'
                """, state,providerId,id);
    }
}
