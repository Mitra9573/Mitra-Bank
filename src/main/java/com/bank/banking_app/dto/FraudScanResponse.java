package com.bank.banking_app.dto;

import java.time.Instant;

public record FraudScanResponse(

    int highValueAlerts,

    int frequentTransferAlerts,

    int failedLoginAlerts,

    int totalNewAlerts,

    Instant scannedAt

) {}
