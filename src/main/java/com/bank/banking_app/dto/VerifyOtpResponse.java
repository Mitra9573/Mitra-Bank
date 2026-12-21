package com.bank.banking_app.dto;

public record VerifyOtpResponse(String resetToken, String message) {
    @Override public String toString() { return "VerifyOtpResponse[redacted]"; }
}
