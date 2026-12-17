package com.bank.banking_app.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.IntegrityCheckResponse;
import com.bank.banking_app.dto.IntegrityReportResponse;
import com.bank.banking_app.repository.IntegrityRepository;
import com.bank.banking_app.security.CurrentUserService;

@Service
public class IntegrityService {

    private static final Logger log =
        LoggerFactory.getLogger(
            IntegrityService.class
        );

    private final IntegrityRepository
        integrityRepository;

    private final CurrentUserService
        currentUserService;

    public IntegrityService(
            IntegrityRepository integrityRepository,
            CurrentUserService currentUserService) {

        this.integrityRepository =
            integrityRepository;

        this.currentUserService =
            currentUserService;
    }

    // ==========================================
    // GENERATE FINANCIAL INTEGRITY REPORT
    // ==========================================

    @Transactional(
        readOnly = true,
        isolation = Isolation.REPEATABLE_READ
    )
    public IntegrityReportResponse generateReport() {

        // Only ADMIN can generate reports
        currentUserService.requireAdmin();

        List<IntegrityCheckResponse> checks =
            new ArrayList<>();

        // 1. Account balance verification

        checks.add(createCheck(
            "ACCOUNT_BALANCE_VERIFICATION",
            integrityRepository.countNegativeBalances(),
            "No negative balances found",
            "Negative account balances detected"
        ));

        // 2. Ledger verification

        checks.add(createCheck(
            "LEDGER_VERIFICATION",
            integrityRepository
                .countInvalidLedgerTransactions(),
            "No ledger inconsistencies found",
            "Invalid debit or credit entries detected"
        ));

        // 3. Transaction verification

        checks.add(createCheck(
            "TRANSACTION_VERIFICATION",
            integrityRepository.countInvalidTransactions(),
            "No invalid transaction data found",
            "Invalid transaction data detected"
        ));

        // 4. Idempotency verification

        checks.add(createCheck(
            "IDEMPOTENCY_VERIFICATION",
            integrityRepository
                .countInvalidIdempotencyRecords(),
            "No inconsistent completed requests found",
            "Inconsistent idempotency records detected"
        ));

        // 5. Duplicate idempotency verification

        checks.add(createCheck(
            "DUPLICATE_KEY_VERIFICATION",
            integrityRepository
                .countDuplicateIdempotencyKeys(),
            "No duplicate idempotency keys found",
            "Duplicate idempotency key groups detected"
        ));

        // 6. Processing request verification

        checks.add(createCheck(
            "PROCESSING_REQUEST_VERIFICATION",
            integrityRepository
                .countStaleProcessingRequests(),
            "No stale processing requests found",
            "Stale processing requests detected"
        ));

        // 7. Reconciliation verification

        checks.add(createCheck(
            "RECONCILIATION_VERIFICATION",
            integrityRepository
                .countInvalidReconciliationBatches(),
            "Reconciliation batch totals are consistent",
            "Reconciliation batch inconsistencies detected"
        ));

        int totalChecks = checks.size();

        int passedChecks = (int) checks.stream()
            .filter(check ->
                "PASS".equals(check.status())
            )
            .count();

        int failedChecks =
            totalChecks - passedChecks;

        String overallStatus =
            failedChecks == 0
                ? "HEALTHY"
                : "ISSUES_DETECTED";

        if (failedChecks == 0) {

            log.info(
                "Financial integrity checks passed. Total: {}",
                totalChecks
            );

        } else {

            log.warn(
                "Financial integrity issues detected. Failed checks: {}",
                failedChecks
            );
        }

        return new IntegrityReportResponse(

            overallStatus,

            totalChecks,

            passedChecks,

            failedChecks,

            Instant.now(),

            List.copyOf(checks)
        );
    }

    // ==========================================
    // CREATE INDIVIDUAL CHECK RESULT
    // ==========================================

    private IntegrityCheckResponse createCheck(
            String checkName,
            long violationCount,
            String successMessage,
            String failureMessage) {

        boolean passed = violationCount == 0;

        return new IntegrityCheckResponse(

            checkName,

            passed ? "PASS" : "FAIL",

            violationCount,

            passed
                ? successMessage
                : failureMessage
        );
    }
}
