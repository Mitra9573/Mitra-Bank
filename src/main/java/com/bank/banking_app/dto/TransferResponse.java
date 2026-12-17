package com.bank.banking_app.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransferResponse(

    Long transactionId,

    String referenceNumber,

    Long fromAccountId,

    String toAccountNumber,

    BigDecimal amount,

    BigDecimal remainingBalance,

    String transactionType,

    String status,

    LocalDateTime createdAt,

    String message

) {}
