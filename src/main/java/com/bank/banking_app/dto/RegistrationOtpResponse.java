package com.bank.banking_app.dto;

import java.util.UUID;

public record RegistrationOtpResponse(
                UUID challengeId,
                int expiresInSeconds,
                int resendAfterSeconds,
                String message,
                boolean phoneOtpRequired) {

        public RegistrationOtpResponse(UUID challengeId, int expiresInSeconds,
                        int resendAfterSeconds, String message) {
                this(challengeId, expiresInSeconds, resendAfterSeconds, message, false);
        }
}
