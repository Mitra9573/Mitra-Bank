package com.bank.banking_app.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
    // Keep the old JSON key "email"; also accept "identifier".
    @JsonAlias("identifier")
    @NotBlank(message = "Email or account number is required")
    @Size(max = 150, message = "Login identifier is too long")
    String email,

    @NotBlank(message = "Password is required")
    @Size(max = 72, message = "Invalid password")
    String password
) {
    @Override
    public String toString() {
        return "LoginRequest[redacted]";
    }
}
