package com.bank.banking_app.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.bank.banking_app.dto.RegisterResponse;
import com.bank.banking_app.dto.RegistrationOtpRequest;
import com.bank.banking_app.dto.RegistrationOtpResponse;
import com.bank.banking_app.notification.NotificationGateway;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/**
 * Registration email ownership proof. Never logs codes or recipient addresses.
 * Requires PostgreSQL migration 05 and an ordinary REQUIRED AuthService
 * registration transaction using the same JPA/DataSource transaction manager.
 */
@Service
public class RegistrationOtpService {

    private static final Logger log = LoggerFactory.getLogger(RegistrationOtpService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private static final int OTP_TTL = 600;
    private static final int RESEND_WAIT = 60;
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_SENDS = 5;
    private static final int DAY_SECONDS = 86400;

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final EntityManager entityManager;
    private final AuthService authService;
    private final ObjectProvider<NotificationGateway> gatewayProvider;
    private final boolean enabled;
    private final boolean emailEnabled;
    private final String notificationMode;
    private final byte[] secret;

    public RegistrationOtpService(
            JdbcTemplate jdbc,
            PlatformTransactionManager manager,
            EntityManager entityManager,
            AuthService authService,
            ObjectProvider<NotificationGateway> gatewayProvider,
            @Value("${app.registration-otp.enabled:false}") boolean enabled,
            @Value("${app.registration-otp.secret:}") String base64Secret,
            @Value("${app.notifications.email-enabled:true}") boolean emailEnabled,
            @Value("${app.notifications.mode:mock}") String notificationMode) {

        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(manager);
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.entityManager = entityManager;
        this.authService = authService;
        this.gatewayProvider = gatewayProvider;
        this.enabled = enabled;
        this.emailEnabled = emailEnabled;
        this.notificationMode = notificationMode;
        this.secret = decodeSecret(base64Secret);
    }

    private record Reservation(boolean existingCustomer) {
    }

    private record Challenge(byte[] digest, int attempts, boolean active) {
    }

    private record CompletionResult(RegisterResponse response, HttpStatus error) {
    }

    public RegistrationOtpResponse request(
            RegistrationOtpRequest request, String remoteAddress) {

        NotificationGateway gateway = requireEmailGateway();

        String email = normalize(request.email());
        UUID challengeId = UUID.randomUUID();
        String otp = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        byte[] digest = otpDigest(challengeId, email, otp);

        // Claim a new challenge and commit BEFORE the external HTTPS call.
        // The email unique key and conditional UPSERT serialize concurrent resends.
        Reservation reservation = tx.execute(status -> {
            if (!takeQuota("send:ip:" + ipKey(remoteAddress), 10, 3600)
                    || !takeQuota("send:global", 100, DAY_SECONDS)) {
                return null;
            }
            var rows = jdbc.query("""
                    INSERT INTO public.registration_email_challenges AS c (
                        challenge_id, email, otp_hmac, created_at, expires_at,
                        attempts, send_count, send_window_started_at, last_sent_at, used_at
                    )
                    VALUES (?, ?, ?, now(), now() + (? * interval '1 second'),
                        0, 1, now(), now(), NULL)
                    ON CONFLICT (email) DO UPDATE SET
                        challenge_id = EXCLUDED.challenge_id,
                        otp_hmac = EXCLUDED.otp_hmac,
                        created_at = EXCLUDED.created_at,
                        expires_at = EXCLUDED.expires_at,
                        attempts = 0,
                        send_count = CASE
                            WHEN c.send_window_started_at <= now() - interval '24 hours'
                            THEN 1 ELSE c.send_count + 1 END,
                        send_window_started_at = CASE
                            WHEN c.send_window_started_at <= now() - interval '24 hours'
                            THEN now() ELSE c.send_window_started_at END,
                        last_sent_at = now(),
                        used_at = NULL
                    WHERE c.last_sent_at <= now() - (? * interval '1 second')
                      AND (c.send_window_started_at <= now() - interval '24 hours'
                           OR c.send_count < ?)
                    RETURNING challenge_id
                    """, (rs, n) -> rs.getObject(1, UUID.class),
                    challengeId, email, digest, OTP_TTL, RESEND_WAIT, MAX_SENDS);

            if (rows.isEmpty()) {
                return null;
            }
            return new Reservation(customerExists(email));
        });

        if (reservation == null) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Please wait before requesting another verification code.");
        }

        // Do not disclose whether an email already has an account.
        // No registration code is sent to existing customers.
        if (!reservation.existingCustomer()) {
            NotificationGateway.Result result = gateway.send(
                    "real", "EMAIL", email,
                    "Mitra Bank Demo - Registration verification",
                    "Your registration verification code is " + otp
                            + ". It expires in 10 minutes. Do not share this code.");

            // Provider ID is useful for Brevo log correlation. No OTP or address.
            log.info("Registration OTP provider: status={}, code={}, providerId={}",
                    result.status(), result.code(), result.providerId());

            if (!"ACCEPTED".equals(result.status())
                    && !"UNKNOWN".equals(result.status())) {
                // A definite rejection did not send a usable code.
                // Do not alter a newer challenge created by a later request.
                jdbc.update("""
                        UPDATE public.registration_email_challenges
                        SET used_at = clock_timestamp()
                        WHERE challenge_id = ? AND used_at IS NULL
                        """, challengeId);
            }
            // UNKNOWN may have been accepted before a network error;
            // never automatically resend an ambiguous request.
        }

        return new RegistrationOtpResponse(challengeId, OTP_TTL, RESEND_WAIT,
                "If the email is eligible, a verification code will be sent. "
                        + "Check your inbox and spam folder.");
    }

    public RegisterResponse register(
            RegistrationOtpRequest.Completion request, String remoteAddress) {

        requireEmailGateway();
        String email = normalize(request.registration().email());

        CompletionResult outcome = Objects.requireNonNull(tx.execute(status -> {
            if (!takeQuota("verify:ip:" + ipKey(remoteAddress), 30, 3600)) {
                return new CompletionResult(null, HttpStatus.TOO_MANY_REQUESTS);
            }

            var rows = jdbc.query("""
                    SELECT otp_hmac, attempts,
                        (used_at IS NULL AND expires_at > clock_timestamp()) AS active
                    FROM public.registration_email_challenges
                    WHERE challenge_id = ? AND email = ?
                    FOR UPDATE
                    """, (rs, n) -> new Challenge(
                    rs.getBytes("otp_hmac"), rs.getInt("attempts"),
                    rs.getBoolean("active")), request.challengeId(), email);

            if (rows.isEmpty()) {
                return new CompletionResult(null, HttpStatus.BAD_REQUEST);
            }

            Challenge challenge = rows.getFirst();
            if (!challenge.active() || challenge.attempts() >= MAX_ATTEMPTS) {
                return new CompletionResult(null, HttpStatus.BAD_REQUEST);
            }

            if (!MessageDigest.isEqual(challenge.digest(),
                    otpDigest(request.challengeId(), email, request.otp()))) {

                jdbc.update("""
                        UPDATE public.registration_email_challenges
                        SET attempts = attempts + 1
                        WHERE challenge_id = ?
                        """, request.challengeId());

                // Return rather than throw inside tx so the failed attempt commits.
                return new CompletionResult(null, HttpStatus.BAD_REQUEST);
            }

            if (customerExists(email)) {
                return new CompletionResult(null, HttpStatus.BAD_REQUEST);
            }

            int consumed = jdbc.update("""
                    UPDATE public.registration_email_challenges
                    SET used_at = clock_timestamp()
                    WHERE challenge_id = ? AND email = ?
                    AND used_at IS NULL AND expires_at > clock_timestamp()
                    """, request.challengeId(), email);

            if (consumed != 1) {
                return new CompletionResult(null, HttpStatus.BAD_REQUEST);
            }

            // Existing service creates customer and initial account. Its normal
            // REQUIRED transaction must join this transaction, not REQUIRES_NEW.
            RegisterResponse response = authService.register(request.registration());
            entityManager.flush();

            int verified = jdbc.update("""
                    INSERT INTO public.notification_verified_contacts (
                        customer_id, channel, destination, verified_at
                    )
                    SELECT customer_id, 'EMAIL', ?, clock_timestamp()
                    FROM public.customers
                    WHERE email = ?
                    ON CONFLICT (customer_id, channel) DO UPDATE SET
                        destination = EXCLUDED.destination,
                        verified_at = EXCLUDED.verified_at
                    """, email, email);

            if (verified != 1) {
                // Roll back OTP consumption and account/customer together.
                throw new IllegalStateException("Cannot record verified registration email");
            }
            return new CompletionResult(response, null);
        }));

        if (outcome.error() != null) {
            throw new ResponseStatusException(outcome.error(),
                    outcome.error() == HttpStatus.TOO_MANY_REQUESTS
                            ? "Too many verification attempts. Try again later."
                            : "Invalid, expired or unavailable verification code.");
        }
        return outcome.response();
    }

    // Durable fixed-window quotas, shared by all app instances using this DB.
    // Never accept raw X-Forwarded-For values from the public client.
    private boolean takeQuota(String bucket, int max, int seconds) {
        return !jdbc.query("""
                INSERT INTO public.registration_otp_rate_limits AS r
                    (bucket, window_started_at, used_count)
                VALUES (?, now(), 1)
                ON CONFLICT (bucket) DO UPDATE SET
                    used_count = CASE
                        WHEN r.window_started_at <= now() - (? * interval '1 second')
                        THEN 1 ELSE r.used_count + 1 END,
                    window_started_at = CASE
                        WHEN r.window_started_at <= now() - (? * interval '1 second')
                        THEN now() ELSE r.window_started_at END
                WHERE r.window_started_at <= now() - (? * interval '1 second')
                OR r.used_count < ?
                RETURNING used_count
                """, (rs, n) -> rs.getInt(1), bucket, seconds, seconds, seconds, max)
                .isEmpty();
    }

    private boolean customerExists(String email) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM public.customers
                    WHERE LOWER(BTRIM(email)) = ?
                )
                """, Boolean.class, email));
    }

    private NotificationGateway requireEmailGateway() {
        if (!enabled || secret == null || !emailEnabled
                || !"real".equals(notificationMode)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Registration email verification is unavailable.");
        }
        NotificationGateway gateway = gatewayProvider.getIfAvailable();
        if (gateway == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Registration email verification is unavailable.");
        }
        return gateway;
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static byte[] decodeSecret(String value) {
        try {
            byte[] decoded = Base64.getDecoder().decode(value);
            return decoded.length >= 32 ? decoded : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String ipKey(String remoteAddress) {
        return HexFormat.of().formatHex(mac(
                "registration-ip\n" + Objects.toString(remoteAddress, "unknown")));
    }

    private byte[] otpDigest(UUID challengeId, String email, String otp) {
        return mac("registration-otp\n" + challengeId + "\n" + email + "\n" + otp);
    }

    private byte[] mac(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Registration OTP crypto unavailable", ex);
        }
    }
}
