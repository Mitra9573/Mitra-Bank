package com.bank.banking_app.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BeneficiaryRequest(

    @NotBlank(message = "Beneficiary name is required")
    @Size(max = 100)
    String beneficiaryName,

    @NotBlank(message = "Account number is required")
    @Pattern(
        regexp = "^[0-9]{12}$",
        message = "Account number must contain 12 digits"
    )
    String accountNumber,

    @NotBlank(message = "Bank name is required")
    @Size(max = 100)
    String bankName

) {}
// Explanation
// This DTO receives information from Postman or React.
// Example request:
// {
//     "beneficiaryName": "Family Account",
//     "accountNumber": "100000000003",
//     "bankName": "Mitra Bank"
// }
