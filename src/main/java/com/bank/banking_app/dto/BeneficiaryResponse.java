package com.bank.banking_app.dto;

import java.time.LocalDateTime;

public record BeneficiaryResponse(

    Long beneficiaryId,

    Long customerId,

    String beneficiaryName,

    String accountNumber,

    String bankName,

    String status,

    LocalDateTime createdAt

) {}
