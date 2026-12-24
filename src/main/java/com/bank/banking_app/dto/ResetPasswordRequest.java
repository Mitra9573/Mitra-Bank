package com.bank.banking_app.dto;

import com.bank.banking_app.validation.StrongPassword;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Reset token is required")
        @Pattern(regexp = "^[A-Za-z0-9_-]{43}$", message = "Invalid reset link")
        String token,

        @NotBlank(message = "New password is required")
        @StrongPassword
        String newPassword,

        @NotBlank(message = "Confirm your password")
        @Size(max = 72, message = "Invalid confirmation password")
        String confirmPassword
) {
    @AssertTrue(message = "Passwords do not match")
    public boolean isPasswordConfirmed() {
        // Blank values are already reported by @NotBlank.
        return newPassword == null || confirmPassword == null
                || newPassword.equals(confirmPassword);
    }

    @Override
    public String toString() {
        return "ResetPasswordRequest[redacted]";
    }
}