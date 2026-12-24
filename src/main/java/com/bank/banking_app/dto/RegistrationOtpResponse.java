package com.bank.banking_app.dto;

import java.util.UUID;

public record RegistrationOtpResponse(
        UUID challengeId,
        int expiresInSeconds,
        int resendAfterSeconds,
        String message) {
}
