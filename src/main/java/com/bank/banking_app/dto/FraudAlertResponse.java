package com.bank.banking_app.dto;

import java.time.OffsetDateTime;

public record FraudAlertResponse(

    Long alertId,

    Long customerId,

    Long transactionId,

    String alertType,

    String severity,

    String description,

    String status,

    OffsetDateTime createdAt

) {}
