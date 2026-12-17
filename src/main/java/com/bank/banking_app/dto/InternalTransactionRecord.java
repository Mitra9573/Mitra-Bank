package com.bank.banking_app.dto;

import java.math.BigDecimal;

public record InternalTransactionRecord(

    Long transactionId,

    String referenceNumber,

    BigDecimal amount

) {}
