package com.bank.banking_app.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.ExternalTransactionRequest;
import com.bank.banking_app.dto.InternalTransactionRecord;
import com.bank.banking_app.dto.ReconciliationBatchResponse;
import com.bank.banking_app.dto.ReconciliationItemResponse;
import com.bank.banking_app.dto.ReconciliationRequest;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.exception.ResourceNotFoundException;
import com.bank.banking_app.repository.ReconciliationRepository;
import com.bank.banking_app.security.CurrentUserService;

@Service
public class ReconciliationService {

    private static final Logger log =
        LoggerFactory.getLogger(ReconciliationService.class);

    private final ReconciliationRepository
        reconciliationRepository;

    private final CurrentUserService currentUserService;

    public ReconciliationService(
            ReconciliationRepository reconciliationRepository,
            CurrentUserService currentUserService) {

        this.reconciliationRepository =
            reconciliationRepository;

        this.currentUserService = currentUserService;
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public ReconciliationBatchResponse runReconciliation(
            ReconciliationRequest request) {

        // Step 1: Validate ADMIN authorization
        currentUserService.requireAdmin();

        // Step 2: Validate batch date
        LocalDate batchDate = request.batchDate();

        if (batchDate == null
                || batchDate.isAfter(LocalDate.now())
                || batchDate.isBefore(
                    LocalDate.of(1900, 1, 1))) {

            throw new BusinessException(
                "Invalid reconciliation date",
                HttpStatus.BAD_REQUEST
            );
        }

        // Step 3: Prepare external transaction map
        Map<String, BigDecimal> externalMap =
            new LinkedHashMap<>();

        for (ExternalTransactionRequest external :
                request.externalTransactions()) {

            String reference =
                external.referenceNumber().trim();

            BigDecimal amount = external.amount()
                .setScale(2, RoundingMode.UNNECESSARY);

            BigDecimal existingAmount =
                externalMap.putIfAbsent(
                    reference,
                    amount
                );

            if (existingAmount != null) {

                throw new BusinessException(
                    "Duplicate external reference: "
                        + reference,
                    HttpStatus.BAD_REQUEST
                );
            }
        }

        // Step 4: Retrieve internal transactions
        List<InternalTransactionRecord> internalTransactions =
            reconciliationRepository
                .findInternalTransactions(batchDate);

        // Step 5: Generate unique batch reference
        String batchReference =
            "REC-" + UUID.randomUUID();

        Long batchId =
            reconciliationRepository.createBatch(
                batchReference,
                request.sourceName().trim(),
                batchDate
            );

        int totalRecords = 0;
        int matchedRecords = 0;
        int unmatchedRecords = 0;

        // Step 6: Compare internal and external records
        for (InternalTransactionRecord internal :
                internalTransactions) {

            String reference =
                internal.referenceNumber();

            BigDecimal internalAmount =
                internal.amount();

            BigDecimal externalAmount =
                externalMap.remove(reference);

            totalRecords++;

            // Case 1: Missing external transaction
            if (externalAmount == null) {

                reconciliationRepository.saveItem(
                    batchId,
                    internal.transactionId(),
                    reference,
                    internalAmount,
                    null,
                    "MISSING_EXTERNAL",
                    null
                );

                unmatchedRecords++;

                continue;
            }

            // Case 2: Matched transaction
            if (internalAmount.compareTo(externalAmount) == 0) {

                reconciliationRepository.saveItem(
                    batchId,
                    internal.transactionId(),
                    reference,
                    internalAmount,
                    externalAmount,
                    "MATCHED",
                    BigDecimal.ZERO.setScale(2)
                );

                matchedRecords++;

            } else {

                // Case 3: Amount mismatch
                BigDecimal difference =
                    internalAmount.subtract(externalAmount);

                reconciliationRepository.saveItem(
                    batchId,
                    internal.transactionId(),
                    reference,
                    internalAmount,
                    externalAmount,
                    "MISMATCH",
                    difference
                );

                unmatchedRecords++;
            }
        }

        // Case 4: Missing internal transactions
        for (Map.Entry<String, BigDecimal> entry :
                externalMap.entrySet()) {

            reconciliationRepository.saveItem(
                batchId,
                null,
                entry.getKey(),
                null,
                entry.getValue(),
                "MISSING_INTERNAL",
                null
            );

            totalRecords++;
            unmatchedRecords++;
        }

        // Step 7: Complete batch
        reconciliationRepository.completeBatch(
            batchId,
            totalRecords,
            matchedRecords,
            unmatchedRecords
        );

        log.info(
            "Reconciliation completed. batchId={}, "
                + "total={}, matched={}, unmatched={}",
            batchId,
            totalRecords,
            matchedRecords,
            unmatchedRecords
        );

        return findRequiredBatch(batchId);
    }

    // Retrieve all reconciliation batches
    @Transactional(readOnly = true)
    public List<ReconciliationBatchResponse>
            getAllBatches(int page, int size) {

        currentUserService.requireAdmin();

        validatePagination(page, size);

        long offset = (long) page * size;

        return reconciliationRepository
            .findAllBatches(size, offset);
    }

    // Retrieve reconciliation batch by ID
    @Transactional(readOnly = true)
    public ReconciliationBatchResponse
            getBatchById(Long batchId) {

        currentUserService.requireAdmin();

        return findRequiredBatch(batchId);
    }

    // Retrieve reconciliation items
    @Transactional(readOnly = true)
    public List<ReconciliationItemResponse>
            getBatchItems(
                Long batchId,
                int page,
                int size) {

        currentUserService.requireAdmin();

        validatePagination(page, size);

        findRequiredBatch(batchId);

        long offset = (long) page * size;

        return reconciliationRepository
            .findItemsByBatchId(
                batchId,
                size,
                offset
            );
    }

    // Validate batch ID and retrieve batch
    private ReconciliationBatchResponse
            findRequiredBatch(Long batchId) {

        if (batchId == null || batchId <= 0) {

            throw new BusinessException(
                "Invalid reconciliation batch ID",
                HttpStatus.BAD_REQUEST
            );
        }

        return reconciliationRepository
            .findBatchById(batchId)
            .orElseThrow(() ->
                new ResourceNotFoundException(
                    "Reconciliation batch not found"
                )
            );
    }

    // Validate pagination
    private void validatePagination(
            int page,
            int size) {

        if (page < 0 || size < 1 || size > 100) {

            throw new BusinessException(
                "Invalid pagination parameters",
                HttpStatus.BAD_REQUEST
            );
        }
    }
}
