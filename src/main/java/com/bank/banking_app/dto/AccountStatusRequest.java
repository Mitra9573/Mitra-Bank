package com.bank.banking_app.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record AccountStatusRequest(

    @NotBlank(message = "Account status is required")

    @Pattern(
        regexp = "ACTIVE|BLOCKED|CLOSED",
        message = "Status must be ACTIVE, BLOCKED or CLOSED"
    )

    String status

) {}

