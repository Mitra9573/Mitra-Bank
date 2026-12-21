package com.bank.banking_app.security;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/** Reject tokens issued before a successful password reset. */
@Component
public class PasswordSessionValidator implements OAuth2TokenValidator<Jwt> {
    private final JdbcTemplate jdbc;

    public PasswordSessionValidator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        try {
            long id = Long.parseLong(jwt.getSubject());
            Object versionClaim = jwt.getClaims().get("auth_version");

            // Missing version means a token from before this deployment.
            if (versionClaim == null) {
                return invalid();
            }
            long version = Long.parseLong(versionClaim.toString());

            List<Long> versions = jdbc.queryForList("""
                    SELECT auth_version FROM customers
                    WHERE customer_id = ? AND status = 'ACTIVE'
                    """, Long.class, id);

            return versions.size() == 1 && versions.getFirst() == version
                    ? OAuth2TokenValidatorResult.success()
                    : invalid();
        } catch (NumberFormatException ex) {
            return invalid();
        }
    }

    private OAuth2TokenValidatorResult invalid() {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error(
                "invalid_token", "Session is no longer valid", null));
    }
}
