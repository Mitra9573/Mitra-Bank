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

    public AndroidSmsRelayService(JdbcTemplate jdbc, @Value("${DEMO_SMS_RELAY_KEY:}") String key) {
        this.jdbc = jdbc;
        this.key = key.getBytes(StandardCharsets.UTF_8);
    }

    public record Job(UUID id, String destination, String body) {}
    private record Tester(String destination, UUID challengeId, byte[] challengeHash, int attempts, boolean live) {}

    private Tester approved(long customerId) {
        var rows = jdbc.query("""
                SELECT d.destination, d.challenge_id, d.challenge_hash, d.challenge_attempts,
                       COALESCE(d.challenge_expires > now(), false) AS live
                FROM public.demo_sms_testers d JOIN public.customers c USING(customer_id)
                WHERE d.customer_id=? AND d.approved_until > now() AND c.status='ACTIVE'
                  AND c.role='CUSTOMER' AND c.phone=d.destination
                FOR UPDATE OF d
                """, (r,n) -> new Tester(r.getString(1), r.getObject(2, UUID.class),
                        r.getBytes(3), r.getInt(4), r.getBoolean(5)), customerId);
        if (rows.isEmpty())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Demo SMS approval required");
        return rows.getFirst();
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
        Tester tester = approved(customerId);
        // A newly requested code suspends any previous enrollment until confirmed.
        Integer count = jdbc.queryForObject("""
                SELECT count(*)::int FROM public.demo_sms_jobs
                WHERE customer_id=? AND kind='VERIFY' AND created_at > now()-interval '24 hours'
                """, Integer.class, customerId);
        Boolean recent = jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM public.demo_sms_jobs WHERE customer_id=? AND kind='VERIFY'
                  AND created_at > now()-interval '60 seconds')
                """, Boolean.class, customerId);
        if (count != null && count >= 3 || Boolean.TRUE.equals(recent))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Verification request limit reached");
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
                """, id, customerId, tester.destination(),
                "Mitra Bank DEMO: Your SMS enrollment code is " + code + ". Valid 10 minutes. Do not share.");
    }

    @Transactional
    public boolean confirm(long customerId, String code) {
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
        jdbc.update("""
                UPDATE public.demo_sms_testers SET verified_at=NULL,consented_at=NULL,
                    challenge_id=NULL,challenge_hash=NULL,challenge_expires=NULL
                WHERE customer_id=?
                """, customerId);
        jdbc.update("""
                UPDATE public.demo_sms_jobs SET status='CANCELLED',body=NULL,finished_at=now()
                WHERE customer_id=? AND status='PENDING'
                """, customerId);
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
