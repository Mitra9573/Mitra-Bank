package com.bank.banking_app.notification;

import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.security.CurrentUserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
@ConditionalOnProperty(name = "app.email-verification.enabled", havingValue = "true")
public class EmailVerificationService {
    private static final Logger log =
            LoggerFactory.getLogger(EmailVerificationService.class);

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final CurrentUserService currentUser;
    private final NotificationGateway gateway;
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();
    private final String mode;
    private final boolean emailEnabled;

    public EmailVerificationService(JdbcTemplate jdbc, PlatformTransactionManager manager,
            CurrentUserService currentUser, NotificationGateway gateway,
            @Value("${EMAIL_VERIFICATION_SECRET}") String secret,
            @Value("${app.notifications.mode:mock}") String mode,
            @Value("${app.notifications.email-enabled:true}") boolean emailEnabled) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(manager);
        this.currentUser = currentUser;
        this.gateway = gateway;
        this.mode = mode;
        this.emailEnabled = emailEnabled;
        byte[] bytes = Base64.getDecoder().decode(secret);
        if (bytes.length < 32) {
            throw new IllegalArgumentException("Email verification secret must contain at least 32 bytes");
        }
        this.key = new SecretKeySpec(bytes, "HmacSHA256");
    }

    public record Status(boolean verified, String message) {}
    private record Contact(long id, String email, long authVersion) {}
    private record Challenge(UUID id, byte[] hash) {}
    private record Pending(String email, String otp) {
        @Override public String toString() { return "Pending[redacted]"; }
    }

    private Customer customer() {
        Customer customer = currentUser.getCurrentCustomer();
        if (!"CUSTOMER".equals(customer.getRole())) {
            throw new BusinessException("Customer access required", HttpStatus.FORBIDDEN);
        }
        return customer;
    }

    // Lock the authoritative customer row before making decisions about its current email.
    // The auth version must still match the authenticated session.
    private Contact lockContact(Customer user) {
        var rows = jdbc.query("""
            SELECT customer_id, lower(btrim(email)), auth_version
            FROM public.customers
            WHERE customer_id=? AND status='ACTIVE' AND role='CUSTOMER'
              AND auth_version=?
            FOR UPDATE
            """, (rs, n) -> new Contact(rs.getLong(1), rs.getString(2), rs.getLong(3)),
            user.getCustomerId(), user.getAuthVersion());
        if (rows.isEmpty()) {
            throw new BusinessException("Session expired. Please log in again.", HttpStatus.UNAUTHORIZED);
        }
        return rows.getFirst();
    }

    private boolean verified(Contact contact) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT EXISTS (
                SELECT 1 FROM public.notification_verified_contacts
                WHERE customer_id=? AND channel='EMAIL' AND destination=?
            )
            """, Boolean.class, contact.id(), contact.email()));
    }

    public Status status() {
        Customer user = customer();
        return tx.execute(s -> {
            Contact contact = lockContact(user);
            boolean confirmed = verified(contact);
            return new Status(confirmed, confirmed ? "Email verified" : "Verify your registered email");
        });
    }

    public Status requestCode() {
        Customer user = customer();
        if (!"real".equals(mode) || !emailEnabled) {
            throw new BusinessException("Email verification is currently unavailable",
                HttpStatus.SERVICE_UNAVAILABLE);
        }
        Pending pending = tx.execute(s -> {
            Contact c = lockContact(user);
            if (verified(c)) return null;
            UUID id = UUID.randomUUID();
            String otp = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
            byte[] hash = mac(c, id, otp);
            // One active code per customer, one request per minute, five per 24-hour window.
            // The rate counters survive code consumption, expiry and process restarts.
            int updated = jdbc.update("""
                INSERT INTO public.notification_email_challenges AS previous (
                    customer_id, challenge_id, destination, auth_version, otp_mac,
                    expires_at, attempts, used_at, last_sent_at, window_started_at, send_count)
                VALUES (?, ?, ?, ?, ?, now() + interval '10 minutes', 0, NULL, now(), now(), 1)
                ON CONFLICT (customer_id) DO UPDATE SET
                    challenge_id=EXCLUDED.challenge_id, destination=EXCLUDED.destination,
                    auth_version=EXCLUDED.auth_version, otp_mac=EXCLUDED.otp_mac,
                    expires_at=EXCLUDED.expires_at, attempts=0, used_at=NULL, last_sent_at=now(),
                    window_started_at=CASE WHEN previous.window_started_at <= now() - interval '24 hours'
                        THEN now() ELSE previous.window_started_at END,
                    send_count=CASE WHEN previous.window_started_at <= now() - interval '24 hours'
                        THEN 1 ELSE previous.send_count+1 END
                WHERE previous.last_sent_at <= now() - interval '60 seconds'
                  AND (previous.window_started_at <= now() - interval '24 hours' OR previous.send_count < 5)
                """, c.id(), id, c.email(), c.authVersion(), hash);
            if (updated != 1) {
                throw new BusinessException("Please wait before requesting another code. Maximum five requests per day.",
                    HttpStatus.TOO_MANY_REQUESTS);
            }
            return new Pending(c.email(), otp);
        });
        if (pending == null) return new Status(true, "Email already verified");

        // The challenge is committed before the provider call. No DB lock spans HTTP.
        // The OTP is never returned or logged.
        NotificationGateway.Result result = gateway.send("real", "EMAIL", pending.email(),
            "Mitra Bank Demo - Verify your email",
            "Your code to verify your email for Mitra Bank Demo transaction alerts is "
                + pending.otp() + ". It expires in 10 minutes. Do not share it. "
                + "If you did not request this, ignore this message.");
        log.info(
            "Email verification result: status={}, code={}, providerId={}",
            result.status(),
            result.code(),
            result.providerId()
        );
        if (!"ACCEPTED".equals(result.status())) {
            // Do not automatically resend after an ambiguous provider outcome.
            throw new BusinessException("Delivery could not be confirmed. If a code arrives, enter it; otherwise retry after the cooldown.",
                HttpStatus.SERVICE_UNAVAILABLE);
        }
        return new Status(false, "Verification code requested. Check your inbox.");
    }

    public Status confirm(String otp) {
        Customer user = customer();
        // Failures are returned from the transaction, rather than thrown inside it:
        // otherwise an incorrect code's attempt counter would roll back.
        Boolean success = tx.execute(s -> {
            Contact c = lockContact(user);
            if (verified(c)) return true;
            var rows = jdbc.query("""
                SELECT challenge_id, otp_mac
                FROM public.notification_email_challenges
                WHERE customer_id=? AND destination=? AND auth_version=?
                  AND used_at IS NULL AND otp_mac IS NOT NULL
                  AND expires_at>now() AND attempts<5
                FOR UPDATE
                """, (rs, n) -> new Challenge(rs.getObject(1, UUID.class), rs.getBytes(2)),
                c.id(), c.email(), c.authVersion());
            if (rows.isEmpty()) return false;
            Challenge challenge = rows.getFirst();
            if (!MessageDigest.isEqual(challenge.hash(), mac(c, challenge.id(), otp))) {
                jdbc.update("""
                    UPDATE public.notification_email_challenges
                    SET attempts=attempts+1,
                        otp_mac=CASE WHEN attempts+1>=5 THEN NULL ELSE otp_mac END
                    WHERE customer_id=? AND challenge_id=?
                    """, c.id(), challenge.id());
                return false;
            }
            jdbc.update("""
                UPDATE public.notification_email_challenges SET used_at=now(), otp_mac=NULL
                WHERE customer_id=? AND challenge_id=?
                """, c.id(), challenge.id());
            jdbc.update("""
                INSERT INTO public.notification_verified_contacts
                    (customer_id, channel, destination, verified_at)
                VALUES (?, 'EMAIL', ?, now())
                ON CONFLICT (customer_id, channel) DO UPDATE
                    SET destination=EXCLUDED.destination, verified_at=EXCLUDED.verified_at
                """, c.id(), c.email());
            return true;
        });
        if (!Boolean.TRUE.equals(success)) {
            throw new BusinessException("Code is invalid, expired or no longer usable. Request a new code.",
                HttpStatus.BAD_REQUEST);
        }
        return new Status(true, "Email verified. Future transaction email alerts are enabled.");
    }

    private byte[] mac(Contact c, UUID challenge, String otp) {
        try {
            Mac hmac = Mac.getInstance("HmacSHA256");
            hmac.init(key);
            String input = "notification-email-v1\n" + c.id() + "\n" + c.authVersion()
                + "\n" + challenge + "\n" + c.email() + "\n" + otp;
            return hmac.doFinal(input.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Email verification unavailable", e);
        }
    }
}