package com.bank.banking_app.security;

import java.time.Instant;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import org.springframework.stereotype.Service;

import com.bank.banking_app.entity.Customer;

@Service
public class JwtService {

    private final JwtEncoder jwtEncoder;

    @Value("${app.jwt.issuer}")
    private String issuer;

    @Value("${app.jwt.expiration-seconds}")
    private long expirationSeconds;

    public JwtService(JwtEncoder jwtEncoder) {

        this.jwtEncoder = jwtEncoder;
    }

    public String generateToken(Customer customer) {

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()

                .issuer(issuer)

                .issuedAt(now)

                .expiresAt(
                    now.plusSeconds(expirationSeconds)
                )

                .subject(
                    customer.getCustomerId().toString()
                )

                .claim(
                    "roles",
                    List.of(customer.getRole())
                )

                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
            JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }

    public long getExpirationSeconds() {

        return expirationSeconds;
    }
}
