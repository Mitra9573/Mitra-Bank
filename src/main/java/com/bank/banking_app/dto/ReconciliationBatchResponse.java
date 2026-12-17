package com.bank.banking_app.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ReconciliationBatchResponse(

        Long batchId,

        String batchReference,

        String sourceName,

        LocalDate batchDate,

        String status,

        int totalRecords,

        int matchedRecords,

        int unmatchedRecords,

        LocalDateTime createdAt

) {}