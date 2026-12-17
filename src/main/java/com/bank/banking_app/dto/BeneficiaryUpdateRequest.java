package com.bank.banking_app.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BeneficiaryUpdateRequest(

    @NotBlank(message = "Beneficiary name is required")
    @Size(max = 100)
    String beneficiaryName

) {}

// Customers can update the beneficiary display name but 
// cannot modify the destination account number.
// Example:
// {
//     "beneficiaryName": "Monthly Rent"
// }
