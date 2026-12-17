package com.bank.banking_app.service;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.IdempotencyRecord;
import com.bank.banking_app.dto.TransferRequest;
import com.bank.banking_app.dto.TransferResponse;
import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.repository.IdempotencyRepository;
import com.bank.banking_app.security.CurrentUserService;
import com.bank.banking_app.util.RequestHashUtil;

import tools.jackson.databind.ObjectMapper;

@Service
public class IdempotencyService {

    private final IdempotencyRepository repository;
    private final PaymentService paymentService;
    private final CurrentUserService currentUserService;
    private final ObjectMapper objectMapper;

    // NEW: JdbcTemplate for PostgreSQL lock timeout
    private final JdbcTemplate jdbcTemplate;

    // Constructor Injection
    public IdempotencyService(
            IdempotencyRepository repository,
            PaymentService paymentService,
            CurrentUserService currentUserService,
            ObjectMapper objectMapper,
            JdbcTemplate jdbcTemplate) {

        this.repository = repository;
        this.paymentService = paymentService;
        this.currentUserService = currentUserService;
        this.objectMapper = objectMapper;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(
        isolation = Isolation.READ_COMMITTED
    )
    public TransferResponse processTransfer(
            String key,
            TransferRequest request) {

        // Step 0: NEW - Configure database lock timeout
        // Applies only to the current transaction
        jdbcTemplate.execute(
                "SET LOCAL lock_timeout = '5s'"
        );

        // Step 1: Identify authenticated customer
        Customer customer =
                currentUserService.getCurrentCustomer();

        if (!"CUSTOMER".equals(customer.getRole())) {

            throw new BusinessException(
                    "Access denied",
                    HttpStatus.FORBIDDEN
            );
        }

        Long customerId = customer.getCustomerId();

        // Step 2: Validate idempotency key
        if (key == null ||
                !key.matches("[A-Za-z0-9_-]{1,100}")) {

            throw new BusinessException(
                    "Invalid idempotency key",
                    HttpStatus.BAD_REQUEST
            );
        }

        // Step 3: Generate request hash
        String requestHash =
                RequestHashUtil.generateHash(request);

        // Step 4: Atomically reserve the key
        int inserted = repository.reserveKey(
                customerId,
                key,
                requestHash
        );

        // Step 5: Handle existing request
        if (inserted == 0) {

            IdempotencyRecord existing =
                    repository.findByKey(customerId, key)
                            .orElseThrow(() ->
                                new IllegalStateException(
                                    "Idempotency record not found"
                                )
                            );

            // Same key with different request
            if (!requestHash.equals(
                    existing.requestHash())) {

                throw new BusinessException(
                    "Idempotency key already used "
                    + "with different request data",
                    HttpStatus.CONFLICT
                );
            }

            // Return original completed response
            if ("COMPLETED".equals(existing.status())) {

                return objectMapper.readValue(
                        existing.response(),
                        TransferResponse.class
                );
            }

            throw new BusinessException(
                    "Request is not completed",
                    HttpStatus.CONFLICT
            );
        }

        // Step 6: Execute existing payment logic
        TransferResponse response =
                paymentService.transferFunds(request);

        // Step 7: Convert response into JSON
        String responseJson =
                objectMapper.writeValueAsString(response);

        // Step 8: Complete idempotency record
        int updated = repository.completeRequest(
                customerId,
                key,
                response.transactionId(),
                responseJson
        );

        if (updated != 1) {

            throw new IllegalStateException(
                    "Unable to complete idempotency record"
            );
        }

        // Step 9: Return transfer response
        return response;
    }
}