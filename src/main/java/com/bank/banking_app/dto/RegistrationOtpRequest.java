package com.bank.banking_app.dto;

import java.util.Locale;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegistrationOtpRequest(

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email address")
        @Size(max = 150, message = "Email must not exceed 150 characters")
        String email

) {

    public RegistrationOtpRequest {
        if (email != null) {
            email = email.trim()
                    .toLowerCase(Locale.ROOT);
        }
    }

    @Override
    public String toString() {
        return "RegistrationOtpRequest[redacted]";
    }

    // The existing RegisterRequest validation continues to apply.
    public record Completion(

            @NotNull(message = "Challenge ID is required")
            UUID challengeId,

            @NotBlank(message = "OTP is required")
            @Pattern(
                    regexp = "[0-9]{6}",
                    message = "Enter a valid 6-digit OTP"
            )
            String otp,

            @NotNull(message = "Registration details are required")
            @Valid
            RegisterRequest registration

    ) {

        @Override
        public String toString() {
            return "RegistrationOtpRequest.Completion[redacted]";
        }
    }
}