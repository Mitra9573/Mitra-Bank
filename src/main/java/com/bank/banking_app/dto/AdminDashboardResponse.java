package com.bank.banking_app.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record AdminDashboardResponse(

    long totalCustomers,

    long activeCustomers,

    long totalAccounts,

    long activeAccounts,

    long blockedAccounts,

    long closedAccounts,

    BigDecimal totalAccountBalance,

    long totalTransactions,

    long successfulTransactions,

    long failedTransactions,

    long pendingTransactions,

    long reversedTransactions,

    long todaySuccessfulTransfers,

    BigDecimal todayTransferAmount,

    long openFraudAlerts,

    long highSeverityOpenAlerts,

    Long latestReconciliationBatchId,

    long latestReconciliationUnmatchedRecords,

    Instant generatedAt

) {}
