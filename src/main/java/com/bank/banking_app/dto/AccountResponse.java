package com.bank.banking_app.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AccountResponse(

    Long accountId,

    Long customerId,

    String accountNumber,

    String accountType,

    BigDecimal balance,

    String status,

    LocalDateTime createdAt

) {}

// Expected response:
// {
//     "accountId": 1,
//     "customerId": 2,
//     "accountNumber": "100000000001",
//     "accountType": "SAVINGS",
//     "balance": 0.00,
//     "status": "ACTIVE",
//     "createdAt": "2026-12-07T11:30:00"
// }
// The account number and timestamp are illustrative.
