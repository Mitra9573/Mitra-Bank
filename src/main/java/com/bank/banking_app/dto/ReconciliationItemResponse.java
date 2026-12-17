package com.bank.banking_app.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ReconciliationItemResponse(

    Long reconciliationItemId,

    Long batchId,

    Long transactionId,

    String externalReference,

    BigDecimal internalAmount,

    BigDecimal externalAmount,

    String status,

    BigDecimal difference,

    LocalDateTime createdAt

) {}
