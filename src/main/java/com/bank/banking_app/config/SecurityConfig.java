package com.bank.banking_app.config;

import java.util.Base64;

import jakarta.servlet.DispatcherType;

import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.bank.banking_app.security.CustomUserDetailsService;
import com.bank.banking_app.security.JwtVersionValidator;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

        @Value("${app.jwt.secret}")
        private String jwtSecret;

        @Value("${app.jwt.issuer}")
        private String issuer;

        // ==========================================
        // 1. PASSWORD ENCODER
        // ==========================================

        @Bean
        public PasswordEncoder passwordEncoder() {

                return new BCryptPasswordEncoder(12);
        }

        // ==========================================
        // 2. AUTHENTICATION MANAGER
        // ==========================================
        @Bean
        public UrlBasedCorsConfigurationSource corsConfigurationSource(
                        @Value("${app.cors.allowed-origin}") String allowedOrigin) {

                CorsConfiguration configuration = new CorsConfiguration();

                configuration.setAllowedOrigins(
                                List.of(allowedOrigin));

                configuration.setAllowedMethods(
                                List.of(
                                                "GET",
                                                "POST",
                                                "PUT",
                                                "PATCH",
                                                "DELETE",
                                                "OPTIONS",
                                                "HEAD"));

                configuration.setAllowedHeaders(
                                List.of("*"));

                configuration.setMaxAge(3600L);

                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();

                source.registerCorsConfiguration(
                                "/**",
                                configuration);

                return source;
        }

        @Bean
        public AuthenticationManager authenticationManager(
                        CustomUserDetailsService userDetailsService,
                        PasswordEncoder passwordEncoder) {

                DaoAuthenticationProvider provider = new DaoAuthenticationProvider(
                                userDetailsService);

                provider.setPasswordEncoder(passwordEncoder);

                return new ProviderManager(provider);
        }

        // ==========================================
        // 3. JWT SECRET KEY
        // ==========================================

        @Bean
        public SecretKey jwtSecretKey() {

                byte[] keyBytes = Base64.getDecoder().decode(jwtSecret);

                if (keyBytes.length < 32) {

                        throw new IllegalArgumentException(
                                        "JWT secret must contain at least 32 bytes");
                }

                return new SecretKeySpec(
                                keyBytes,
                                "HmacSHA256");
        }

        // ==========================================
        // 4. JWT ENCODER
        // ==========================================

        @Bean
        public JwtEncoder jwtEncoder(
                        SecretKey secretKey) {

                return new NimbusJwtEncoder(
                                new ImmutableSecret<>(secretKey));
        }

        // ==========================================
        // 5. JWT DECODER
        // ==========================================

        @Bean
        public JwtDecoder jwtDecoder(
                        SecretKey secretKey, JwtVersionValidator versionValidator) {

                NimbusJwtDecoder decoder = NimbusJwtDecoder

                                .withSecretKey(secretKey)

                                .macAlgorithm(MacAlgorithm.HS256)

                                .build();

                decoder.setJwtValidator(

                                new DelegatingOAuth2TokenValidator<>(
                                                JwtValidators.createDefaultWithIssuer(issuer),
                                                versionValidator)

                );

                return decoder;
        }

        // ==========================================
        // 6. JWT AUTHENTICATION CONVERTER
        // ==========================================

        @Bean
        public JwtAuthenticationConverter jwtAuthenticationConverter() {

                JwtAuthenticationConverter converter = new JwtAuthenticationConverter();

                converter.setJwtGrantedAuthoritiesConverter(jwt -> {

                        List<String> roles = jwt.getClaimAsStringList("roles");

                        if (roles == null) {
                                return List.of();
                        }

                        return roles.stream()
                                        .filter(role -> role != null)
                                        .map(role -> role.trim())
                                        .map(role -> role.startsWith("ROLE_")
                                                        ? role
                                                        : "ROLE_" + role)
                                        .map(role -> (GrantedAuthority) new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                                        role))
                                        .toList();
                });

                return converter;
        }

        // ==========================================
        // 7. SECURITY FILTER CHAIN
        // ==========================================

        @Bean
        public SecurityFilterChain securityFilterChain(
                        HttpSecurity http,
                        JwtAuthenticationConverter converter)
                        throws Exception {

                http

                                // ==================================
                                // CORS CONFIGURATION - RENDER DEPLOYMENT
                                // ==================================

                                // Use existing CorsConfig.java configuration

                                .cors(Customizer.withDefaults())

                                // ==================================
                                // CSRF CONFIGURATION
                                // ==================================

                                // Stateless Bearer JWT APIs

                                .csrf(csrf -> csrf.disable())

                                // ==================================
                                // SESSION MANAGEMENT
                                // ==================================

                                .sessionManagement(session ->

                                session.sessionCreationPolicy(

                                                SessionCreationPolicy.STATELESS

                                )

                                )

                                // ==================================
                                // API AUTHORIZATION RULES
                                // ==================================

                                .authorizeHttpRequests(auth -> auth

                                                // Allow only internal error dispatches to expose the
                                                // original HTTP error. Normal requests remain protected.
                                                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()

                                                // ==============================
                                                // PUBLIC APIs
                                                // ==============================

                                                .requestMatchers(

                                                                "/api/health",

                                                                "/api/auth/register",

                                                                "/api/auth/login"

                                                ).permitAll()

                                                // ==============================
                                                // DISABLE OLD CUSTOMER CREATION
                                                // ==============================

                                                .requestMatchers(

                                                                HttpMethod.POST,

                                                                "/api/customers"

                                                ).denyAll()

                                                // ==============================
                                                // CUSTOMER MANAGEMENT
                                                // ADMIN ONLY
                                                // ==============================

                                                .requestMatchers(

                                                                "/api/customers",

                                                                "/api/customers/**"

                                                ).hasRole("ADMIN")

                                                // ==============================
                                                // ACCOUNT CREATION
                                                // ADMIN ONLY
                                                // ==============================

                                                .requestMatchers(

                                                                HttpMethod.POST,

                                                                "/api/accounts"

                                                ).hasRole("ADMIN")

                                                // ==============================
                                                // ACCOUNT STATUS MANAGEMENT
                                                // ADMIN ONLY
                                                // ==============================

                                                .requestMatchers(

                                                                HttpMethod.PATCH,

                                                                "/api/accounts/**"

                                                ).hasRole("ADMIN")

                                                // ==============================
                                                // ACCOUNT VIEWING
                                                // ADMIN AND CUSTOMER
                                                // ==============================

                                                .requestMatchers(

                                                                HttpMethod.GET,

                                                                "/api/accounts",

                                                                "/api/accounts/**"

                                                ).hasAnyRole("ADMIN", "CUSTOMER")

                                                // ==============================
                                                // DAY 6 - BENEFICIARY MANAGEMENT
                                                // CUSTOMER ONLY
                                                // ==============================

                                                .requestMatchers(

                                                                "/api/beneficiaries",

                                                                "/api/beneficiaries/**"

                                                ).hasRole("CUSTOMER")

                                                // ==============================
                                                // DAY 7 & 8 - PAYMENTS
                                                // CUSTOMER ONLY
                                                // ==============================

                                                .requestMatchers(HttpMethod.GET, "/api/transfers/options")
                                                .hasRole("CUSTOMER")

                                                .requestMatchers(

                                                                HttpMethod.POST,
                                                                "/api/payments/transfer"

                                                ).hasRole("CUSTOMER")

                                                // ==============================
                                                // DAY 9 - TRANSACTION HISTORY
                                                // CUSTOMER ONLY
                                                // ==============================

                                                .requestMatchers(

                                                                HttpMethod.GET,

                                                                "/api/transactions",

                                                                "/api/transactions/**"

                                                ).hasRole("CUSTOMER")

                                                // ==============================
                                                // DAY 10 PART 1 - AUDIT LOGS
                                                // ADMIN ONLY
                                                // ==============================

                                                .requestMatchers(

                                                                HttpMethod.GET,

                                                                "/api/audit-logs",

                                                                "/api/audit-logs/**"

                                                ).hasRole("ADMIN")

                                                // ==============================
                                                // DAY 10 PART 2 - RECONCILIATION
                                                // ADMIN ONLY
                                                // ==============================

                                                .requestMatchers(

                                                                "/api/reconciliation",

                                                                "/api/reconciliation/**"

                                                ).hasRole("ADMIN")

                                                // ==============================
                                                // DAY 10 PART 3 - FINANCIAL INTEGRITY
                                                // ADMIN ONLY
                                                // ==============================

                                                .requestMatchers(

                                                                HttpMethod.GET,

                                                                "/api/integrity/report"

                                                ).hasRole("ADMIN")

                                                // ==============================
                                                // DAY 10 PART 4 - FRAUD MONITORING
                                                // ADMIN ONLY
                                                // ==============================

                                                .requestMatchers(

                                                                "/api/fraud",

                                                                "/api/fraud/**"

                                                ).hasRole("ADMIN")

                                                // ==============================
                                                // DAY 10 PART 5 - ADMIN DASHBOARD
                                                // ADMIN ONLY
                                                // ==============================

                                                .requestMatchers(

                                                                HttpMethod.GET,

                                                                "/api/admin/dashboard"

                                                ).hasRole("ADMIN")

                                                // ==============================
                                                // DAY 11 - CUSTOMER PROFILE
                                                // CUSTOMER ONLY
                                                // ==============================

                                                // Get personal information
                                                // Retrieve saved profile photo

                                                .requestMatchers(

                                                                HttpMethod.GET,

                                                                "/api/profile",

                                                                "/api/profile/image"

                                                ).hasRole("CUSTOMER")

                                                // Upload or replace profile photo

                                                .requestMatchers(

                                                                HttpMethod.PUT,

                                                                "/api/profile/image"

                                                ).hasRole("CUSTOMER")

                                                // Delete profile photo

                                                .requestMatchers(

                                                                HttpMethod.DELETE,

                                                                "/api/profile/image"

                                                ).hasRole("CUSTOMER")

                                                // ==============================
                                                // PUBLIC PASSWORD RESET APIs
                                                // ==============================
                                                .requestMatchers(
                                                                "/api/auth/forgot-password",
                                                                "/api/auth/verify-otp",
                                                                "/api/auth/reset-password")
                                                .permitAll()

                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/api/profile/email-verification")
                                                .hasRole("CUSTOMER")

                                                .requestMatchers(
                                                                HttpMethod.POST,
                                                                "/api/profile/email-verification/request",
                                                                "/api/profile/email-verification/confirm")
                                                .hasRole("CUSTOMER")

                                                // ==============================
                                                // PUBLIC REGISTRATION OTP API
                                                // ==============================
                                                .requestMatchers(
                                                                HttpMethod.POST,
                                                                "/api/auth/register/otp/request")
                                                .permitAll()

                                                // ==============================
                                                // DENY ALL OTHER REQUESTS
                                                // ==============================
                                                .requestMatchers(HttpMethod.POST,
                                                                "/api/push/register",
                                                                "/api/push/unregister",
                                                                "/api/push/unregister-all")
                                                .hasRole("CUSTOMER")

                                                .anyRequest().denyAll()

                                )

                                // ==================================
                                // JWT RESOURCE SERVER CONFIGURATION
                                // ==================================

                                .oauth2ResourceServer(oauth2 ->

                                oauth2.jwt(jwt ->

                                jwt.jwtAuthenticationConverter(
                                                converter)

                                )

                                )

                                // Disable default login page

                                .formLogin(form -> form.disable())

                                // Disable HTTP Basic authentication

                                .httpBasic(basic -> basic.disable());

                return http.build();
        }
}
