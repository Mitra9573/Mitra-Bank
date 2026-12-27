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
import com.bank.banking_app.notification.TwilioVerificationService;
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
    // Avoid sharing a still-active provider verification SID across registrations.
    private static final int PHONE_RESEND_WAIT = 660;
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
    private final TwilioVerificationService twilio;
    private final boolean phoneRequired;

    public RegistrationOtpService(
            JdbcTemplate jdbc,
            PlatformTransactionManager manager,
            EntityManager entityManager,
            AuthService authService,
            ObjectProvider<NotificationGateway> gatewayProvider,
            TwilioVerificationService twilio,
            @Value("${app.registration-phone-otp.enabled:false}") boolean phoneRequired,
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
        this.twilio = twilio;
        this.phoneRequired = phoneRequired;
    }

    private record Reservation(boolean existingCustomer) {
    }

    private record Challenge(byte[] digest, int attempts, boolean active) {
    }

    private record CompletionResult(RegisterResponse response, HttpStatus error) {
    }

    private record PhoneRow(String providerSid, String state, int attempts, boolean active) {
    }

    private record PhoneClaim(String providerSid, boolean alreadyVerified, HttpStatus error) {
    }

    public RegistrationOtpResponse request(
            RegistrationOtpRequest request, String remoteAddress) {

        NotificationGateway gateway = requireEmailGateway();
        String email = normalize(request.email());
        String phone = request.phone();
        if (phoneRequired && (phone == null || phone.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Enter a valid mobile number before requesting verification.");
        }
        if (phoneRequired && !twilio.configured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Mobile verification is unavailable.");
        }

        int resendWait = phoneRequired ? PHONE_RESEND_WAIT : RESEND_WAIT;
        UUID challengeId = UUID.randomUUID();
        String otp = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        byte[] digest = otpDigest(challengeId, email, otp);

        // Commit reservations BEFORE external HTTPS calls.
        Reservation reservation = tx.execute(status -> {
            if (!takeQuota("send:ip:" + ipKey(remoteAddress), 10, 3600)
                    || !takeQuota("send:global", 100, DAY_SECONDS))
                return null;
            if (phoneRequired) {
                String key = HexFormat.of().formatHex(mac("registration-phone\n" + phone));
                if (!takeQuota("phone:cooldown:" + key, 1, PHONE_RESEND_WAIT)
                        || !takeQuota("phone:daily:" + key, MAX_SENDS, DAY_SECONDS)
                        || !takeQuota("phone:global", 30, DAY_SECONDS))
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
                    challengeId, email, digest, OTP_TTL, resendWait, MAX_SENDS);
            if (rows.isEmpty())
                return null;
            return new Reservation(customerExists(email)
                    || (phoneRequired && phoneExists(phone)));
        });

        if (reservation == null) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Please wait before requesting another verification code.");
        }

        // Existing account and provider failure responses stay generic.
        if (!reservation.existingCustomer()) {
            NotificationGateway.Result result = gateway.send(
                    "real", "EMAIL", email,
                    "Mitra Bank Demo - Registration verification",
                    "Your registration verification code is " + otp
                            + ". It expires in 10 minutes. Do not share this code.");
            log.info("Registration email OTP provider: status={}, code={}",
                    result.status(), result.code());

            if (!"ACCEPTED".equals(result.status()) && !"UNKNOWN".equals(result.status())) {
                invalidateEmail(challengeId);
            } else if (phoneRequired) {
                String providerSid = twilio.start(phone);
                if (providerSid == null) {
                    invalidateEmail(challengeId);
                    log.warn("Registration mobile verification could not be started");
                } else {
                    // A provider SID may be reused by Verify until expiry. Never
                    // associate one SID with multiple registration challenges.
                    int captured = jdbc.update("""
                            INSERT INTO public.registration_phone_challenges
                                (challenge_id, phone, provider_sid, expires_at)
                            SELECT challenge_id, ?, ?, expires_at
                            FROM public.registration_email_challenges
                            WHERE challenge_id = ? AND email = ?
                              AND used_at IS NULL AND expires_at > clock_timestamp()
                            ON CONFLICT DO NOTHING
                            """, phone, providerSid, challengeId, email);
                    if (captured != 1) {
                        invalidateEmail(challengeId);
                        log.warn("Registration mobile verification could not be bound");
                    }
                }
            }
        }

        return new RegistrationOtpResponse(challengeId, OTP_TTL, resendWait,
                phoneRequired
                        ? "If eligible, verification codes will be sent to your email and mobile. Check both inboxes."
                        : "If the email is eligible, a verification code will be sent. Check your inbox and spam folder.",
                phoneRequired);
    }

    public RegisterResponse register(
            RegistrationOtpRequest.Completion request, String remoteAddress) {

        requireEmailGateway();
        String email = normalize(request.registration().email());
        String phone = request.registration().phone();

        if (phoneRequired) {
            if (request.phoneOtp() == null || !request.phoneOtp().matches("[0-9]{6}")
                    || phone == null || phone.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Both email and mobile verification codes are required.");
            }
            if (!twilio.configured()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Mobile verification is unavailable.");
            }

            // Validate the email proof and reserve exactly one phone check.
            // This short transaction commits failed-attempt counts first.
            PhoneClaim claim = Objects.requireNonNull(tx.execute(status -> {
                if (!takeQuota("verify:ip:" + ipKey(remoteAddress), 30, 3600)) {
                    return new PhoneClaim(null, false, HttpStatus.TOO_MANY_REQUESTS);
                }
                HttpStatus error = checkEmail(request, email);
                if (error != null)
                    return new PhoneClaim(null, false, error);
                var rows = jdbc.query("""
                        SELECT provider_sid, state, attempts,
                               expires_at > clock_timestamp() AS active
                        FROM public.registration_phone_challenges
                        WHERE challenge_id = ? AND phone = ?
                        FOR UPDATE
                        """, (rs, n) -> new PhoneRow(rs.getString("provider_sid"),
                        rs.getString("state"), rs.getInt("attempts"),
                        rs.getBoolean("active")), request.challengeId(), phone);
                if (rows.isEmpty() || !rows.getFirst().active()) {
                    return new PhoneClaim(null, false, HttpStatus.BAD_REQUEST);
                }
                PhoneRow row = rows.getFirst();
                if ("VERIFIED".equals(row.state())) {
                    return new PhoneClaim(row.providerSid(), true, null);
                }
                if (!"PENDING".equals(row.state()) || row.attempts() >= MAX_ATTEMPTS) {
                    return new PhoneClaim(null, false, HttpStatus.BAD_REQUEST);
                }
                int claimed = jdbc.update("""
                        UPDATE public.registration_phone_challenges
                        SET state = 'CHECKING', attempts = attempts + 1, updated_at = clock_timestamp()
                        WHERE challenge_id = ? AND phone = ? AND state = 'PENDING'
                        """, request.challengeId(), phone);
                return claimed == 1
                        ? new PhoneClaim(row.providerSid(), false, null)
                        : new PhoneClaim(null, false, HttpStatus.BAD_REQUEST);
            }));
            reject(claim.error());

            if (!claim.alreadyVerified()) {
                // Twilio call is outside every DB transaction and row lock.
                TwilioVerificationService.CheckResult check = twilio.check(claim.providerSid(), phone,
                        request.phoneOtp());
                String next = switch (check) {
                    case APPROVED -> "VERIFIED";
                    case INVALID -> "PENDING";
                    case UNAVAILABLE -> "UNAVAILABLE";
                };
                int saved = jdbc.update("""
                        UPDATE public.registration_phone_challenges
                        SET state = ?, updated_at = clock_timestamp()
                        WHERE challenge_id = ? AND phone = ? AND provider_sid = ?
                          AND state = 'CHECKING' AND expires_at > clock_timestamp()
                        """, next, request.challengeId(), phone, claim.providerSid());

                if (saved != 1 || check != TwilioVerificationService.CheckResult.APPROVED) {
                    // Fail closed after ambiguous provider outcome, never assume approval.
                    reject(check == TwilioVerificationService.CheckResult.UNAVAILABLE
                            ? HttpStatus.SERVICE_UNAVAILABLE
                            : HttpStatus.BAD_REQUEST);
                }
            }
        }

        CompletionResult outcome = Objects.requireNonNull(tx.execute(status -> {
            if (!phoneRequired && !takeQuota("verify:ip:" + ipKey(remoteAddress), 30, 3600)) {
                return new CompletionResult(null, HttpStatus.TOO_MANY_REQUESTS);
            }
            HttpStatus error = checkEmail(request, email);
            if (error != null)
                return new CompletionResult(null, error);
            if (customerExists(email) || (phoneRequired && phoneExists(phone))) {
                return new CompletionResult(null, HttpStatus.BAD_REQUEST);
            }

            // Consume the verified phone and email atomically with customer/account
            // creation.
            if (phoneRequired) {
                int consumedPhone = jdbc.update("""
                        UPDATE public.registration_phone_challenges
                        SET state = 'USED', updated_at = clock_timestamp()
                        WHERE challenge_id = ? AND phone = ? AND state = 'VERIFIED'
                          AND expires_at > clock_timestamp()
                        """, request.challengeId(), phone);
                if (consumedPhone != 1)
                    return new CompletionResult(null, HttpStatus.BAD_REQUEST);
            }
            int consumed = jdbc.update("""
                    UPDATE public.registration_email_challenges
                    SET used_at = clock_timestamp()
                    WHERE challenge_id = ? AND email = ?
                    AND used_at IS NULL AND expires_at > clock_timestamp()
                    """, request.challengeId(), email);
            if (consumed != 1) {
                // Roll back any phone consumption if email expired mid-completion.
                status.setRollbackOnly();
                return new CompletionResult(null, HttpStatus.BAD_REQUEST);
            }

            RegisterResponse response = authService.register(request.registration());
            entityManager.flush();
            saveVerifiedContact(email, "EMAIL", email);
            if (phoneRequired)
                saveVerifiedContact(email, "SMS", phone);

            return new CompletionResult(response, null);
        }));
        reject(outcome.error());
        return outcome.response();
    }

    /** Must run within the caller's REQUIRED transaction. */
    private HttpStatus checkEmail(RegistrationOtpRequest.Completion request, String email) {
        var rows = jdbc.query("""
                SELECT otp_hmac, attempts,
                    (used_at IS NULL AND expires_at > clock_timestamp()) AS active
                FROM public.registration_email_challenges
                WHERE challenge_id = ? AND email = ?
                FOR UPDATE
                """, (rs, n) -> new Challenge(rs.getBytes("otp_hmac"),
                rs.getInt("attempts"), rs.getBoolean("active")), request.challengeId(), email);
        if (rows.isEmpty())
            return HttpStatus.BAD_REQUEST;
        Challenge challenge = rows.getFirst();
        if (!challenge.active() || challenge.attempts() >= MAX_ATTEMPTS)
            return HttpStatus.BAD_REQUEST;
        if (!MessageDigest.isEqual(challenge.digest(),
                otpDigest(request.challengeId(), email, request.otp()))) {
            jdbc.update("""
                    UPDATE public.registration_email_challenges SET attempts = attempts + 1
                    WHERE challenge_id = ?
                    """, request.challengeId());
            return HttpStatus.BAD_REQUEST;
        }
        return null;
    }

    private void saveVerifiedContact(String email, String channel, String destination) {
        int verified = jdbc.update("""
                INSERT INTO public.notification_verified_contacts
                    (customer_id, channel, destination, verified_at)
                SELECT customer_id, ?, ?, clock_timestamp()
                FROM public.customers WHERE email = ?
                ON CONFLICT (customer_id, channel) DO UPDATE SET
                  destination = EXCLUDED.destination,
                  verified_at = EXCLUDED.verified_at
                """, channel, destination, email);
        if (verified != 1)
            throw new IllegalStateException("Cannot record verified registration contact");
    }

    private void invalidateEmail(UUID challengeId) {
        jdbc.update("""
                UPDATE public.registration_email_challenges SET used_at = clock_timestamp()
                WHERE challenge_id = ? AND used_at IS NULL
                """, challengeId);
    }

    private boolean phoneExists(String phone) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM public.customers WHERE phone = ?)
                """, Boolean.class, phone));
    }

    private static void reject(HttpStatus error) {
        if (error != null) {
            throw new ResponseStatusException(error,
                    error == HttpStatus.TOO_MANY_REQUESTS
                            ? "Too many verification attempts. Try again later."
                            : error == HttpStatus.SERVICE_UNAVAILABLE
                                    ? "Verification unavailable. Please request a new code after the cooldown."
                                    : "Invalid, expired or unavailable verification code.");
        }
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
