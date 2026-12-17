package com.bank.banking_app.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

public record ReconciliationRequest(

    @NotBlank(message = "Source name is required")
    @Size(max = 100)
    String sourceName,

    @NotNull(message = "Batch date is required")
    @PastOrPresent(
        message = "Batch date cannot be in the future"
    )
    LocalDate batchDate,

    @NotNull(message = "External transactions are required")
    @Size(
        max = 10000,
        message = "Maximum 10000 external records allowed"
    )
    List<@NotNull @Valid ExternalTransactionRequest>
        externalTransactions

) {}
