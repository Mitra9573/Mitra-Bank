
package com.bank.banking_app.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(

        Long transactionId,

        String referenceNumber,

        Long fromAccountId,

        Long toAccountId,

        String senderName,

        String receiverName,

        BigDecimal amount,

        String direction,

        String transactionType,

        String status,

        LocalDateTime createdAt

) {}
