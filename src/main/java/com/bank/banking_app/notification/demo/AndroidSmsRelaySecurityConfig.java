package com.bank.banking_app.notification.demo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
@ConditionalOnProperty(name="demo.sms.enabled", havingValue="true")
public class AndroidSmsRelaySecurityConfig {
    @Bean
    @Order(10)
    SecurityFilterChain demoSmsRelayChain(HttpSecurity http,
            @Value("${DEMO_SMS_RELAY_KEY:}") String key) throws Exception {
        if (!key.matches("[0-9a-fA-F]{64}"))
            throw new IllegalStateException("DEMO_SMS_RELAY_KEY must be 64 random hex characters");
        byte[] expected = key.getBytes(StandardCharsets.UTF_8);
        // Only this narrowly scoped chain accepts the relay key. Never grant customer/admin roles.
        OncePerRequestFilter relayKeyFilter = new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                    FilterChain chain) throws ServletException, IOException {
                response.setHeader("Cache-Control", "no-store");
                String supplied = request.getHeader("X-Demo-Sms-Key");
                if (supplied == null || !MessageDigest.isEqual(expected, supplied.getBytes(StandardCharsets.UTF_8))) {
                    response.setStatus(401);
                    return;
                }
                chain.doFilter(request, response);
            }
        };
        return http.securityMatcher("/api/internal/demo-sms/**")
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(c -> c.disable())
                .addFilterBefore(relayKeyFilter, AuthorizationFilter.class)
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.POST, "/api/internal/demo-sms/claim",
                                "/api/internal/demo-sms/result").permitAll()
                        .anyRequest().denyAll())
                .build();
    }

    @Bean
    @Order(11)
    SecurityFilterChain demoSmsCustomerChain(HttpSecurity http,
            JwtAuthenticationConverter converter) throws Exception {
        return http.securityMatcher("/api/demo-sms/**")
                .cors(Customizer.withDefaults())
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(c -> c.disable())
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/api/demo-sms/status").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.POST, "/api/demo-sms/request",
                                "/api/demo-sms/confirm", "/api/demo-sms/disable").hasRole("CUSTOMER")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter)))
                .build();
    }
}
