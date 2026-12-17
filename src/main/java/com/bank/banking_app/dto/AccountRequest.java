// This class receives account creation information from React or Postman.

package com.bank.banking_app.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record AccountRequest(

    @NotNull(message = "Customer ID is required")
    @Positive(message = "Invalid customer ID")
    Long customerId,

    @NotBlank(message = "Account type is required")
    @Pattern(
        regexp = "SAVINGS|CURRENT",
        message = "Account type must be SAVINGS or CURRENT"
    )
    String accountType

) {}

// Request example:
// {
//     "customerId": 2,
//     "accountType": "SAVINGS"
// }
// We do not accept balance, account number or account status from the client during account creation. The backend controls these values.
