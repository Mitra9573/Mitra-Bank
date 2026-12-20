
package com.bank.banking_app.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        Long transactionId,
        String referenceNumber,
        String senderName,
        String receiverName,
        Long fromAccountId,
        Long toAccountId,
        BigDecimal amount,
        String direction,
        String transactionType,
        String status,
        String reason,
        LocalDateTime createdAt
) {}
