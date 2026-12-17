package com.bank.banking_app.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TransferRequest(

    @NotNull(message = "Sender account ID is required")
    @Positive(message = "Invalid sender account ID")
    Long fromAccountId,

    @NotNull(message = "Beneficiary ID is required")
    @Positive(message = "Invalid beneficiary ID")
    Long beneficiaryId,

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01",
                message = "Amount must be greater than zero")
    @Digits(integer = 17, fraction = 2,
            message = "Invalid amount format")
    BigDecimal amount

) {}
