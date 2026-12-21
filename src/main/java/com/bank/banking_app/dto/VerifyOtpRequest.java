package com.bank.banking_app.dto;

import jakarta.validation.constraints.*;
import com.bank.banking_app.validation.InputRules;

public record VerifyOtpRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email")
        @Size(max = 150)
        String email,

        @NotBlank(message = "OTP is required")
        @Pattern(regexp = "^[0-9]{6}$", message = "Enter the six-digit OTP")
        String otp
) {
    public VerifyOtpRequest { email = InputRules.trim(email); }
    @Override public String toString() { return "VerifyOtpRequest[redacted]"; }
}

