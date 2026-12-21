package com.bank.banking_app.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.ResetPasswordRequest;
import com.bank.banking_app.exception.BusinessException;

/**
 * PostgreSQL-backed reset flow.
 * Every issue or redemption locks the same customer row first.
 * The database stores only a SHA-256 digest of the random reset token.
 */
@Service
public class PasswordResetStore {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;

    public PasswordResetStore(JdbcTemplate jdbc, PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
    }

    public record ResetDelivery(String email, String token) {
        @Override
        public String toString() {
            return "ResetDelivery[redacted]";
        }
    }
    private record CustomerRow(Long id, String email) {}

    @Transactional
    public Optional<ResetDelivery> issue(String submittedEmail) {
        String email = submittedEmail.trim().toLowerCase(Locale.ROOT);

        List<CustomerRow> rows = jdbc.query("""
                SELECT customer_id, email
                FROM customers
                WHERE lower(email) = ?
                  AND status = 'ACTIVE'
                  AND role = 'CUSTOMER'
                  AND password IS NOT NULL AND password <> ''
                FOR UPDATE
                """, (rs, n) -> new CustomerRow(
                        rs.getLong("customer_id"), rs.getString("email")), email);

        if (rows.size() != 1) {
            return Optional.empty();
        }

        CustomerRow customer = rows.getFirst();
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        // One outstanding token per customer. Requests within the cooldown do
        // not replace the existing token or cause another email.
        int changed = jdbc.update("""
                INSERT INTO password_reset_requests
                    (customer_id, token_hash, requested_at, expires_at)
                VALUES (?, ?, statement_timestamp(),
                        statement_timestamp() + INTERVAL '15 minutes')
                ON CONFLICT (customer_id) DO UPDATE SET
                    token_hash = EXCLUDED.token_hash,
                    requested_at = EXCLUDED.requested_at,
                    expires_at = EXCLUDED.expires_at
                WHERE password_reset_requests.requested_at
                    <= statement_timestamp() - INTERVAL '60 seconds'
                """, customer.id(), digest(token));

        return changed == 1
                ? Optional.of(new ResetDelivery(customer.email(), token))
                : Optional.empty();
    }

    @Transactional
    public String redeem(ResetPasswordRequest request) {
        String password = request.newPassword();
        if (!password.equals(request.confirmPassword())) {
            throw new BusinessException("Passwords do not match", HttpStatus.BAD_REQUEST);
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(
                    "Password must not exceed 72 UTF-8 bytes", HttpStatus.BAD_REQUEST);
        }

        String hash = digest(request.token());
        List<Long> ids = jdbc.queryForList("""
                SELECT customer_id FROM password_reset_requests
                WHERE token_hash = ?
                  AND expires_at > statement_timestamp()
                """, Long.class, hash);

        if (ids.size() != 1) {
            throw invalidLink();
        }

        Long id = ids.getFirst();
        List<String> emails = jdbc.queryForList("""
                SELECT email FROM customers
                WHERE customer_id = ?
                  AND role = 'CUSTOMER'
                  AND status = 'ACTIVE'
                FOR UPDATE
                """, String.class, id);

        if (emails.size() != 1) {
            throw invalidLink();
        }

        // Recheck and consume after obtaining the customer lock. A parallel
        // redemption or newly issued token cannot be redeemed a second time.
        int consumed = jdbc.update("""
                DELETE FROM password_reset_requests
                WHERE customer_id = ? AND token_hash = ?
                  AND expires_at > statement_timestamp()
                """, id, hash);

        if (consumed != 1) {
            throw invalidLink();
        }

        int changed = jdbc.update("""
                UPDATE customers
                SET password = ?,
                    auth_version = auth_version + 1,
                    row_version = row_version + 1
                WHERE customer_id = ?
                """, passwordEncoder.encode(password), id);

        if (changed != 1) {
            throw invalidLink();
        }

        return emails.getFirst();
    }

    private static String digest(String token) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static BusinessException invalidLink() {
        return new BusinessException(
                "Reset link is invalid or expired. Request a new link.",
                HttpStatus.BAD_REQUEST);
    }
}
