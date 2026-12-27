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
        @NotBlank(message = "Email is required") @Email(message = "Invalid email address") @Size(max = 150, message = "Email must not exceed 150 characters") String email,

        // Null is allowed for legacy email-only clients. Required by the service
        // when registration phone verification is enabled.
        @Pattern(regexp = "(?:\\+91[6-9][0-9]{9}|\\+(?!91)[1-9][0-9]{6,14})", message = "Enter a valid mobile number with country code") String phone) {

    public RegistrationOtpRequest {
        if (email != null)
            email = email.trim().toLowerCase(Locale.ROOT);
        if (phone != null) {
            phone = phone.trim();
            if (phone.isEmpty())
                phone = null;
        }
    }

    public RegistrationOtpRequest(String email) {
        this(email, null);
    }

    @Override
    public String toString() {
        return "RegistrationOtpRequest[redacted]";
    }

    public record Completion(
            @NotNull(message = "Challenge ID is required") UUID challengeId,
            @NotBlank(message = "Email OTP is required") @Pattern(regexp = "[0-9]{6}", message = "Enter a valid 6-digit email OTP") String otp,
            @Pattern(regexp = "[0-9]{6}", message = "Enter a valid 6-digit mobile OTP") String phoneOtp,
            @NotNull(message = "Registration details are required") @Valid RegisterRequest registration) {

        public Completion(UUID challengeId, String otp, RegisterRequest registration) {
            this(challengeId, otp, null, registration);
        }

        @Override
        public String toString() {
            return "RegistrationOtpRequest.Completion[redacted]";
        }
    }
}
