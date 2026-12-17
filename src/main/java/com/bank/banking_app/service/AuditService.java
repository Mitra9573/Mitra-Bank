package com.bank.banking_app.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.AuditResponse;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.repository.AuditRepository;
import com.bank.banking_app.security.CurrentUserService;

import tools.jackson.databind.ObjectMapper;

@Service
public class AuditService {

    private final AuditRepository auditRepository;
    private final CurrentUserService currentUserService;
    private final ObjectMapper objectMapper;

    // Constructor injection
    public AuditService(
            AuditRepository auditRepository,
            CurrentUserService currentUserService,
            ObjectMapper objectMapper) {

        this.auditRepository = auditRepository;
        this.currentUserService = currentUserService;
        this.objectMapper = objectMapper;
    }

    // ==========================================
    // FUND TRANSFER AUDIT
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void logFundTransfer(
            Long customerId,
            Long transactionId,
            Long fromAccountId,
            Long toAccountId,
            BigDecimal amount,
            BigDecimal oldBalance,
            BigDecimal newBalance) {

        String oldValues =
                objectMapper.writeValueAsString(
                        Map.of(
                                "balance", oldBalance
                        )
                );

        String newValues =
                objectMapper.writeValueAsString(
                        Map.of(
                                "fromAccountId", fromAccountId,
                                "toAccountId", toAccountId,
                                "amount", amount,
                                "balance", newBalance,
                                "status", "SUCCESS"
                        )
                );

        auditRepository.saveAudit(
                customerId,
                transactionId,
                "FUND_TRANSFER",
                "TRANSACTION",
                transactionId,
                oldValues,
                newValues
        );
    }

    // ==========================================
    // CUSTOMER REGISTRATION AUDIT
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void logRegistration(Long customerId) {

        String newValues =
                objectMapper.writeValueAsString(
                        Map.of(
                                "role", "CUSTOMER",
                                "status", "ACTIVE"
                        )
                );

        auditRepository.saveAudit(
                customerId,
                null,
                "CUSTOMER_REGISTERED",
                "CUSTOMER",
                customerId,
                null,
                newValues
        );
    }

    // ==========================================
    // SUCCESSFUL LOGIN AUDIT
    // ==========================================

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logLoginSuccess(Long customerId) {

        String newValues =
                objectMapper.writeValueAsString(
                        Map.of(
                                "status", "SUCCESS"
                        )
                );

        auditRepository.saveAudit(
                customerId,
                null,
                "LOGIN_SUCCESS",
                "CUSTOMER",
                customerId,
                null,
                newValues
        );
    }

    // ==========================================
    // FAILED LOGIN AUDIT
    // ==========================================

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logLoginFailure(Long customerId) {

        String newValues =
                objectMapper.writeValueAsString(
                        Map.of(
                                "status", "FAILED"
                        )
                );

        auditRepository.saveAudit(
                customerId,
                null,
                "LOGIN_FAILED",
                "CUSTOMER",
                customerId,
                null,
                newValues
        );
    }

    // ==========================================
    // GET ALL AUDIT LOGS - ADMIN ONLY
    // ==========================================

    @Transactional(readOnly = true)
    public List<AuditResponse> getAuditLogs(
            int page, int size) {

        // Validate ADMIN access
        currentUserService.requireAdmin();

        // Validate pagination
        if (page < 0 || size < 1 || size > 100) {

            throw new BusinessException(
                    "Invalid pagination parameters",
                    HttpStatus.BAD_REQUEST
            );
        }

        long offset = (long) page * size;

        return auditRepository.findAll(size, offset);
    }
}