package com.bank.banking_app.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.bank.banking_app.validation.InputRules;

public record ForgotPasswordRequest(
                @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address") @Size(max = 150) String email) {
        public ForgotPasswordRequest {
                email = InputRules.trim(email);
        }
}
