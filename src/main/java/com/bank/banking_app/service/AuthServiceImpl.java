
package com.bank.banking_app.service;

import java.math.BigDecimal;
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
import com.bank.banking_app.entity.Account;

import com.bank.banking_app.repository.CustomerRepository;
import com.bank.banking_app.repository.AccountRepository;

import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.security.JwtService;

import jakarta.persistence.EntityManager;

@Service
@Transactional
public class AuthServiceImpl implements AuthService {

        private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

        private static final BigDecimal INITIAL_BALANCE = new BigDecimal("500.00");

        private final CustomerRepository customerRepository;
        private final AccountRepository accountRepository;
        private final EntityManager entityManager;
        private final PasswordEncoder passwordEncoder;
        private final AuthenticationManager authenticationManager;
        private final JwtService jwtService;
        private final AuditService auditService;

        public AuthServiceImpl(
                        CustomerRepository customerRepository,
                        AccountRepository accountRepository,
                        EntityManager entityManager,
                        PasswordEncoder passwordEncoder,
                        AuthenticationManager authenticationManager,
                        JwtService jwtService,
                        AuditService auditService) {

                this.customerRepository = customerRepository;
                this.accountRepository = accountRepository;
                this.entityManager = entityManager;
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
                                        HttpStatus.CONFLICT);
                }

                // Step 3: Validate password length
                if (request.password()
                                .getBytes(StandardCharsets.UTF_8).length > 72) {

                        throw new BusinessException(
                                        "Password must not exceed 72 UTF-8 bytes",
                                        HttpStatus.BAD_REQUEST);
                }

                // Step 4: Create customer
                Customer customer = new Customer();

                customer.setFullName(request.fullName());
                customer.setEmail(email);
                customer.setPhone(request.phone());
                customer.setAddress(request.address());

                // Step 5: Encrypt password
                customer.setPassword(
                                passwordEncoder.encode(request.password()));

                // Step 6: Set role and status
                customer.setRole("CUSTOMER");
                customer.setStatus("ACTIVE");

                // Step 7: Save customer
                Customer savedCustomer = customerRepository.saveAndFlush(customer);

                // Step 8: Automatically create bank account
                Account account = new Account();

                account.setCustomer(savedCustomer);

                account.setAccountNumber(generateAccountNumber());

                account.setAccountType("SAVINGS");

                account.setBalance(new BigDecimal("500.00"));

                account.setStatus("ACTIVE");

                // Step 9: Save account
                Account savedAccount = accountRepository.saveAndFlush(account);

                log.info(
                                "Initial bank account created: accountId={}, customerId={}, balance={}",
                                savedAccount.getAccountId(),
                                savedCustomer.getCustomerId(),
                                savedAccount.getBalance());

                // Step 10: Registration audit
                auditService.logRegistration(
                                savedCustomer.getCustomerId());

                // Step 11: Log registration
                log.info(
                                "Customer registered successfully: customerId={}, role={}",
                                savedCustomer.getCustomerId(),
                                savedCustomer.getRole());

                // Step 12: Return response
                return new RegisterResponse(
                                savedCustomer.getCustomerId(),
                                savedCustomer.getFullName(),
                                savedCustomer.getEmail(),
                                savedCustomer.getRole(),
                                savedCustomer.getStatus(),
                                "Customer registered successfully with initial balance of Rs. 500");
        }

        // ==========================================
        // GENERATE UNIQUE ACCOUNT NUMBER
        // ==========================================

        private String generateAccountNumber() {

                Number number = (Number) entityManager
                                .createNativeQuery(
                                                "SELECT nextval('account_number_seq')")
                                .getSingleResult();

                return number.toString();
        }

        // ==========================================
        // CUSTOMER AND ADMIN LOGIN
        // ==========================================

        @Override
        @Transactional(readOnly = true)
        public LoginResponse login(LoginRequest request) {

                String email = request.email()
                                .trim()
                                .toLowerCase(Locale.ROOT);

                if (request.password()
                                .getBytes(StandardCharsets.UTF_8).length > 72) {

                        recordFailedLogin(email);

                        throw new BusinessException(
                                        "Invalid email or password",
                                        HttpStatus.UNAUTHORIZED);
                }

                try {

                        authenticationManager.authenticate(
                                        new UsernamePasswordAuthenticationToken(
                                                        email,
                                                        request.password()));

                } catch (AuthenticationException ex) {

                        recordFailedLogin(email);

                        throw new BusinessException(
                                        "Invalid email or password",
                                        HttpStatus.UNAUTHORIZED);
                }

                Customer customer = customerRepository
                                .findByEmailIgnoreCase(email)
                                .orElseThrow(() -> {

                                        auditService.logLoginFailure(null);

                                        return new BusinessException(
                                                        "Invalid email or password",
                                                        HttpStatus.UNAUTHORIZED);
                                });

                if (!"ACTIVE".equals(customer.getStatus())) {

                        auditService.logLoginFailure(
                                        customer.getCustomerId());

                        throw new BusinessException(
                                        "Invalid email or password",
                                        HttpStatus.UNAUTHORIZED);
                }

                String token = jwtService.generateToken(customer);

                auditService.logLoginSuccess(
                                customer.getCustomerId());

                log.info(
                                "Customer authenticated: customerId={}",
                                customer.getCustomerId());

                return new LoginResponse(
                                customer.getCustomerId(),
                                customer.getFullName(),
                                customer.getEmail(),
                                customer.getRole(),
                                token,
                                "Bearer",
                                jwtService.getExpirationSeconds(),
                                "Login successful");
        }

        // ==========================================
        // FAILED LOGIN AUDIT
        // ==========================================

        private void recordFailedLogin(String email) {

                Long customerId = customerRepository
                                .findByEmailIgnoreCase(email)
                                .map(Customer::getCustomerId)
                                .orElse(null);

                auditService.logLoginFailure(customerId);

                log.warn(
                                "Authentication failed: customerId={}",
                                customerId);
        }
}
