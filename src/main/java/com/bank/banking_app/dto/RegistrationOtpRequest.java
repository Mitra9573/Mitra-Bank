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
        @NotBlank @Email @Size(max = 150) String email) {

    public RegistrationOtpRequest {
        if (email != null) {
            email = email.trim().toLowerCase(Locale.ROOT);
        }
    }

    @Override
    public String toString() {
        return "RegistrationOtpRequest[redacted]";
    }

    // The existing RegisterRequest validation continues to apply.
    public record Completion(
            @NotNull UUID challengeId,
            @NotBlank @Pattern(regexp = "[0-9]{6}") String otp,
            @NotNull @Valid RegisterRequest registration) {

        @Override
        public String toString() {
            return "RegistrationOtpRequest.Completion[redacted]";
        }
    }
}
