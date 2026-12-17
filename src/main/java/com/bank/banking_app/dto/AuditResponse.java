package com.bank.banking_app.dto;

import java.time.LocalDateTime;

public record AuditResponse(

        Long auditId,

        Long customerId,

        Long transactionId,

        String action,

        String entityType,

        Long entityId,

        String oldValues,

        String newValues,

        LocalDateTime createdAt

) {}
