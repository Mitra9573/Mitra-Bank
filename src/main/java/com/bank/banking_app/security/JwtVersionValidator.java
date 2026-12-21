package com.bank.banking_app.security;

import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class JwtVersionValidator implements OAuth2TokenValidator<Jwt> {
    private final JdbcTemplate jdbc;

    public JwtVersionValidator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Identity(long authVersion, String role) {
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        try {
            long id = Long.parseLong(jwt.getSubject());
            Object version = jwt.getClaims().get("ver");
            List<String> roles = jwt.getClaimAsStringList("roles");
            if (id <= 0 || !(version instanceof Number n) || roles == null) {
                return invalid();
            }
            List<Identity> rows = jdbc.query("""
                    SELECT auth_version, role FROM customers
                    WHERE customer_id = ? AND status = 'ACTIVE'
                    """, (rs, row) -> new Identity(rs.getLong("auth_version"),
                    rs.getString("role")), id);
            if (rows.size() != 1 || n.longValue() != rows.getFirst().authVersion()
                    || !roles.equals(List.of(rows.getFirst().role()))) {
                return invalid();
            }
            return OAuth2TokenValidatorResult.success();
        } catch (IllegalArgumentException | DataAccessException ex) {
            // Fail closed; do not log tokens or database credentials.
            return invalid();
        }
    }

    private static OAuth2TokenValidatorResult invalid() {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error(
                "invalid_token", "Authentication expired or invalid", null));
    }
}
