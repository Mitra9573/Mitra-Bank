package com.bank.banking_app.exception;

import java.time.Instant;
import java.util.Map;

public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors,
        String code,
        Map<String, Object> details) {
    // Retain the original constructor for compatibility with other callers.
    public ErrorResponse(Instant timestamp, int status, String error,
            String message, String path, Map<String, String> fieldErrors) {
        this(timestamp, status, error, message, path, fieldErrors, null, Map.of());
    }
}
