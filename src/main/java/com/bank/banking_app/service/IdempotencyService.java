package com.bank.banking_app.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log =
            LoggerFactory.getLogger(IdempotencyService.class);

    private final IdempotencyRepository repository;
    private final PaymentService paymentService;
    private final CurrentUserService currentUserService;
    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbcTemplate;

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

    @Transactional(isolation = Isolation.READ_COMMITTED,
                   rollbackFor = Exception.class)
    public TransferResponse processTransfer(
            String key, TransferRequest request) {

        log.debug("Transfer reached idempotency service");

        Customer customer = currentUserService.getCurrentCustomer();

        if (!"CUSTOMER".equals(customer.getRole())) {
            log.debug("Transfer rejected: customer role required");
            throw new BusinessException(
                    "Access denied: customer role required",
                    HttpStatus.FORBIDDEN);
        }

        if (!"ACTIVE".equals(customer.getStatus())) {
            log.debug("Transfer rejected: inactive customer");
            throw new BusinessException(
                    "Customer is not active", HttpStatus.FORBIDDEN);
        }

        if (key == null || !key.matches("[A-Za-z0-9_-]{1,100}")) {
            throw new BusinessException(
                    "Invalid idempotency key", HttpStatus.BAD_REQUEST);
        }

        // Local to this database transaction.
        jdbcTemplate.execute("SET LOCAL lock_timeout = '5s'");

        Long customerId = customer.getCustomerId();
        String requestHash = RequestHashUtil.generateHash(request);

        int inserted = repository.reserveKey(customerId, key, requestHash);

        if (inserted == 0) {
            IdempotencyRecord existing = repository.findByKey(customerId, key)
                    .orElseThrow(() -> new IllegalStateException(
                            "Idempotency record not found"));

            if (!requestHash.equals(existing.requestHash())) {
                throw new BusinessException(
                        "Idempotency key already used with different request data",
                        HttpStatus.CONFLICT);
            }

            if ("COMPLETED".equals(existing.status())) {
                log.debug("Returning stored transfer response");
                return objectMapper.readValue(
                        existing.response(), TransferResponse.class);
            }

            throw new BusinessException(
                    "Request is not completed", HttpStatus.CONFLICT);
        }

        TransferResponse response = paymentService.transferFunds(request);

        String responseJson = objectMapper.writeValueAsString(response);

        int updated = repository.completeRequest(
                customerId, key, response.transactionId(), responseJson);

        if (updated != 1) {
            throw new IllegalStateException("Unable to complete idempotency record");
        }

        log.debug("Transfer and idempotency response prepared for commit");
        return response;
    }
}
