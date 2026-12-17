package com.bank.banking_app.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.bank.banking_app.dto.RegisterRequest;
import com.bank.banking_app.dto.RegisterResponse;
import com.bank.banking_app.dto.LoginRequest;
import com.bank.banking_app.dto.LoginResponse;

import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.repository.CustomerRepository;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.security.JwtService;

@Service
@Transactional
public class AuthServiceImpl implements AuthService {

    // Logger
    private static final Logger log =
            LoggerFactory.getLogger(AuthServiceImpl.class);

    // Dependencies
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AuditService auditService;

    // Constructor injection
    public AuthServiceImpl(
            CustomerRepository customerRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            AuditService auditService) {

        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    // ==========================================
    // CUSTOMER REGISTRATION
    // ==========================================

    @Override
    public RegisterResponse register(RegisterRequest request) {

        // Step 1: Normalize email
        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        // Step 2: Check duplicate email
        if (customerRepository.existsByEmailIgnoreCase(email)) {

            throw new BusinessException(
                    "Customer email already exists",
                    HttpStatus.CONFLICT
            );
        }

        // Step 3: Validate BCrypt password byte length
        if (request.password()
                .getBytes(StandardCharsets.UTF_8).length > 72) {

            throw new BusinessException(
                    "Password must not exceed 72 UTF-8 bytes",
                    HttpStatus.BAD_REQUEST
            );
        }

        // Step 4: Create customer entity
        Customer customer = new Customer();

        customer.setFullName(request.fullName());
        customer.setEmail(email);
        customer.setPhone(request.phone());
        customer.setAddress(request.address());

        // Step 5: Hash password using BCrypt
        customer.setPassword(
                passwordEncoder.encode(request.password())
        );

        // Step 6: Assign default role and status
        customer.setRole("CUSTOMER");
        customer.setStatus("ACTIVE");

        // Step 7: Save customer into PostgreSQL
        Customer savedCustomer =
                customerRepository.saveAndFlush(customer);

        // Step 8: Store registration audit
        auditService.logRegistration(
                savedCustomer.getCustomerId()
        );

        // Step 9: Application logging
        log.info(
                "Customer registration flushed: customerId={}, role={}",
                savedCustomer.getCustomerId(),
                savedCustomer.getRole()
        );

        // Step 10: Return registration response
        return new RegisterResponse(
                savedCustomer.getCustomerId(),
                savedCustomer.getFullName(),
                savedCustomer.getEmail(),
                savedCustomer.getRole(),
                savedCustomer.getStatus(),
                "Customer registered successfully"
        );
    }

    // ==========================================
    // CUSTOMER AND ADMIN LOGIN
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {

        // Step 1: Normalize email
        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        // Step 2: Validate BCrypt password byte length
        if (request.password()
                .getBytes(StandardCharsets.UTF_8).length > 72) {

            recordFailedLogin(email);

            throw new BusinessException(
                    "Invalid email or password",
                    HttpStatus.UNAUTHORIZED
            );
        }

        // Step 3: Authenticate email and password
        try {

            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            email,
                            request.password()
                    )
            );

        } catch (AuthenticationException ex) {

            // Record failed authentication
            recordFailedLogin(email);

            throw new BusinessException(
                    "Invalid email or password",
                    HttpStatus.UNAUTHORIZED
            );
        }

        // Step 4: Retrieve customer details
        Customer customer = customerRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() -> {

                    auditService.logLoginFailure(null);

                    return new BusinessException(
                            "Invalid email or password",
                            HttpStatus.UNAUTHORIZED
                    );
                });

        // Step 5: Validate customer status
        if (!"ACTIVE".equals(customer.getStatus())) {

            auditService.logLoginFailure(
                    customer.getCustomerId()
            );

            throw new BusinessException(
                    "Invalid email or password",
                    HttpStatus.UNAUTHORIZED
            );
        }

        // Step 6: Generate JWT token
        String token = jwtService.generateToken(customer);

        // Step 7: Store successful login audit
        auditService.logLoginSuccess(
                customer.getCustomerId()
        );

        // Step 8: Application logging
        log.info(
                "Customer authenticated: customerId={}",
                customer.getCustomerId()
        );

        // Step 9: Return login response
        return new LoginResponse(
                customer.getCustomerId(),
                customer.getFullName(),
                customer.getEmail(),
                customer.getRole(),
                token,
                "Bearer",
                jwtService.getExpirationSeconds(),
                "Login successful"
        );
    }

    // ==========================================
    // FAILED LOGIN AUDIT
    // ==========================================

    private void recordFailedLogin(String email) {

        // Find customer ID if customer exists
        Long customerId = customerRepository
                .findByEmailIgnoreCase(email)
                .map(Customer::getCustomerId)
                .orElse(null);

        // Store failed login in separate transaction
        auditService.logLoginFailure(customerId);

        // Application logging
        log.warn(
                "Authentication failed: customerId={}",
                customerId
        );
    }
}