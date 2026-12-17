package com.bank.banking_app.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ExternalTransactionRequest(

    @NotBlank(message = "Reference number is required")
    @Size(max = 100)
    String referenceNumber,

    @NotNull(message = "Amount is required")
    @DecimalMin(
        value = "0.01",
        message = "Amount must be positive"
    )
    @Digits(
        integer = 17,
        fraction = 2,
        message = "Invalid amount format"
    )
    BigDecimal amount

) {}
