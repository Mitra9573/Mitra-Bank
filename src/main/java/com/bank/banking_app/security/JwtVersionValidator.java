package com.bank.banking_app.security;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

// Rejects tokens issued before a password reset (auth_version changed),
// and tokens whose role no longer matches the database.
@Component
public class JwtVersionValidator implements OAuth2TokenValidator<Jwt> {

    private static final Logger log = LoggerFactory.getLogger(JwtVersionValidator.class);

    private final JdbcTemplate jdbc;

    public JwtVersionValidator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Identity(long authVersion, String role) {
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {

        try {
            String subject = jwt.getSubject();

            if (subject == null || subject.isBlank()) {
                return invalid();
            }

            long id = Long.parseLong(subject);

            Object version = jwt.getClaims().get("ver");
            List<String> roles = jwt.getClaimAsStringList("roles");

            if (id <= 0 || !(version instanceof Number tokenVersion) || roles == null) {
                return invalid();
            }

            List<Identity> rows = jdbc.query("""
                    SELECT auth_version, role FROM customers
                    WHERE customer_id = ? AND status = 'ACTIVE'
                    """,
                    (rs, row) -> new Identity(
                            rs.getLong("auth_version"),
                            rs.getString("role")),
                    id);

            if (rows.size() != 1) {
                return invalid();
            }

            Identity current = rows.get(0);

            if (tokenVersion.longValue() != current.authVersion()
                    || !roles.equals(List.of(current.role()))) {
                return invalid();
            }

            return OAuth2TokenValidatorResult.success();

        } catch (RuntimeException ex) {
            // Fail closed. Log only the exception type: never the token,
            // the SQL parameters or database credentials.
            log.debug("JWT version check failed: {}", ex.getClass().getSimpleName());
            return invalid();
        }
    }

    private static OAuth2TokenValidatorResult invalid() {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error(
                "invalid_token", "Authentication expired or invalid", null));
    }
}