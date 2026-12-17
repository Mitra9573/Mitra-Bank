package com.bank.banking_app.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record BeneficiaryStatusRequest(

    @NotBlank(message = "Status is required")
    @Pattern(
        regexp = "ACTIVE|INACTIVE",
        message = "Status must be ACTIVE or INACTIVE"
    )
    String status

) {}

// Beneficiary status lifecycle
// Status	Meaning
// ACTIVE	Eligible for future transfers, subject to further validation
// INACTIVE	Disabled by the customer
// BLOCKED	Restricted by administrative controls
