package com.bank.banking_app.service;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bank.banking_app.dto.ResetPasswordRequest;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.validation.PasswordPolicy;

@Service
public class PasswordResetStore {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final SecretKeySpec otpKey;

    public PasswordResetStore(JdbcTemplate jdbc, PasswordEncoder passwordEncoder,
            @Value("${app.password-reset.otp-secret}") String encodedKey) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        byte[] key = Base64.getDecoder().decode(encodedKey);
        if (key.length < 32)
            throw new IllegalArgumentException("OTP secret needs at least 32 bytes");
        this.otpKey = new SecretKeySpec(key, "HmacSHA256");
    }

    public record OtpDelivery(String email, String otp) {
        @Override
        public String toString() {
            return "OtpDelivery[redacted]";
        }
    }

    private record CustomerRow(long id, String email) {
    }

    private record OtpRow(String codeHash, String nonce, int attempts) {
    }

    // All OTP and reset changes lock the customer first, in a consistent order.
    private List<CustomerRow> lockByEmail(String submittedEmail) {
        return jdbc.query("""
                SELECT customer_id, email FROM customers
                WHERE lower(email) = ? AND status = 'ACTIVE' AND role = 'CUSTOMER'
                  AND password IS NOT NULL AND password <> ''
                FOR UPDATE
                """, (rs, n) -> new CustomerRow(rs.getLong("customer_id"), rs.getString("email")),
                submittedEmail.strip().toLowerCase(Locale.ROOT));
    }

    @Transactional
    public Optional<OtpDelivery> issueOtp(String submittedEmail) {
        var rows = lockByEmail(submittedEmail);
        if (rows.size() != 1)
            return Optional.empty();
        var customer = rows.getFirst();
        String otp = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        String nonce = UUID.randomUUID().toString();
        int changed = jdbc.update("""
                INSERT INTO password_reset_otps
                    (customer_id, code_hash, nonce, requested_at, expires_at, remaining_attempts)
                VALUES (?, ?, ?, statement_timestamp(),
                    statement_timestamp() + INTERVAL '5 minutes', 3)
                ON CONFLICT (customer_id) DO UPDATE SET
                    code_hash = EXCLUDED.code_hash, nonce = EXCLUDED.nonce,
                    requested_at = EXCLUDED.requested_at,
                    expires_at = EXCLUDED.expires_at, remaining_attempts = 3
                WHERE password_reset_otps.requested_at
                    <= statement_timestamp() - INTERVAL '60 seconds'
                """, customer.id(), codeHash(customer.id(), nonce, otp), nonce);
        return changed == 1 ? Optional.of(new OtpDelivery(customer.email(), otp)) : Optional.empty();
    }

    @Transactional
    public Optional<String> verifyOtp(String email, String otp) {
        var customers = lockByEmail(email);
        if (customers.size() != 1)
            return Optional.empty();
        long id = customers.getFirst().id();
        var codes = jdbc.query("""
                SELECT code_hash, nonce, remaining_attempts FROM password_reset_otps
                WHERE customer_id = ? AND expires_at > statement_timestamp()
                  AND remaining_attempts > 0
                """, (rs, n) -> new OtpRow(rs.getString("code_hash"),
                rs.getString("nonce"), rs.getInt("remaining_attempts")), id);
        if (codes.size() != 1)
            return Optional.empty();
        var code = codes.getFirst();
        boolean matches = MessageDigest.isEqual(
                code.codeHash().getBytes(StandardCharsets.US_ASCII),
                codeHash(id, code.nonce(), otp).getBytes(StandardCharsets.US_ASCII));

        if (!matches) {
            // Return normally so that the attempt counter is COMMITTED.
            // Throwing here would roll back the failed-attempt decrement.
            jdbc.update("""
                    UPDATE password_reset_otps
                    SET remaining_attempts = remaining_attempts - 1
                    WHERE customer_id = ? AND remaining_attempts > 0
                    """, id);
            return Optional.empty();
        }

        int consumed = jdbc.update("""
                UPDATE password_reset_otps SET remaining_attempts = 0
                WHERE customer_id = ? AND remaining_attempts > 0
                  AND expires_at > statement_timestamp()
                """, id);
        if (consumed != 1)
            return Optional.empty();

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        // Only a successfully verified OTP may issue a reset authorization.
        jdbc.update("""
                INSERT INTO password_reset_requests
                    (customer_id, token_hash, requested_at, expires_at)
                VALUES (?, ?, statement_timestamp(),
                    statement_timestamp() + INTERVAL '10 minutes')
                ON CONFLICT (customer_id) DO UPDATE SET
                    token_hash = EXCLUDED.token_hash, requested_at = EXCLUDED.requested_at,
                    expires_at = EXCLUDED.expires_at
                """, id, digest(token));
        return Optional.of(token);
    }

    @Transactional
    public String redeem(ResetPasswordRequest request) {
        String password = request.newPassword();
        if (!Objects.equals(password, request.confirmPassword())) {
            throw new BusinessException("Passwords do not match", HttpStatus.BAD_REQUEST,
                    "PASSWORD_MISMATCH", Map.of("confirmPassword", "Passwords do not match"));
        }
        String violation = PasswordPolicy.violation(password);
        if (violation != null) {
            throw new BusinessException(violation, HttpStatus.BAD_REQUEST,
                    "INVALID_PASSWORD", Map.of("newPassword", violation));
        }

        String hash = digest(request.token());
        List<Long> ids = jdbc.queryForList("""
                SELECT customer_id FROM password_reset_requests
                WHERE token_hash = ? AND expires_at > statement_timestamp()
                """, Long.class, hash);
        if (ids.size() != 1)
            throw invalidToken();
        long id = ids.getFirst();
        List<String> emails = jdbc.queryForList("""
                SELECT email FROM customers
                WHERE customer_id = ? AND role = 'CUSTOMER' AND status = 'ACTIVE'
                FOR UPDATE
                """, String.class, id);
        if (emails.size() != 1)
            throw invalidToken();
        int consumed = jdbc.update("""
                DELETE FROM password_reset_requests
                WHERE customer_id = ? AND token_hash = ?
                  AND expires_at > statement_timestamp()
                """, id, hash);
        if (consumed != 1)
            throw invalidToken();

        int changed = jdbc.update("""
                UPDATE customers SET password = ?, auth_version = auth_version + 1,
                    row_version = row_version + 1
                WHERE customer_id = ?
                """, passwordEncoder.encode(password), id);
        if (changed != 1)
            throw invalidToken();

        // Any code issued in parallel before redemption cannot grant another reset.
        jdbc.update("UPDATE password_reset_otps SET remaining_attempts = 0 WHERE customer_id = ?", id);
        return emails.getFirst();
    }

    private String codeHash(long id, String nonce, String otp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(otpKey);
            return HexFormat.of().formatHex(mac.doFinal(
                    (id + ":" + nonce + ":" + otp).getBytes(StandardCharsets.US_ASCII)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("OTP MAC unavailable", ex);
        }
    }

    private static String digest(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static BusinessException invalidToken() {
        return new BusinessException("Reset authorization is invalid or expired. Request a new OTP.",
                HttpStatus.BAD_REQUEST);
    }
}
