package com.bank.banking_app.dto;

import java.math.BigDecimal;
import jakarta.validation.constraints.*;

public record TransferRequest(
                @NotNull(message = "Sender account ID is required") @Positive(message = "Invalid sender account ID") Long fromAccountId,

                @NotNull(message = "Beneficiary ID is required") @Positive(message = "Invalid beneficiary ID") Long beneficiaryId,

                @NotNull(message = "Amount is required") @DecimalMin(value = "0.01", message = "Amount must be greater than zero") @Digits(integer = 13, fraction = 2, message = "Amount exceeds account precision or has more than two decimal places") BigDecimal amount,

                @NotBlank(message = "Transaction reason is required") @Size(max = 255, message = "Reason cannot exceed 255 characters") String reason) {
}
