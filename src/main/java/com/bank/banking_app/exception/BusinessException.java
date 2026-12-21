package com.bank.banking_app.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

public class BusinessException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final Map<String, String> fieldErrors;
    private final Map<String, Object> details;

    public BusinessException(String message, HttpStatus status) {
        this(message, status, null, Map.of(), Map.of());
    }

    public BusinessException(String message, HttpStatus status,
            String code, Map<String, String> fieldErrors) {
        this(message, status, code, fieldErrors, Map.of());
    }

    public BusinessException(String message, HttpStatus status, String code,
            Map<String, String> fieldErrors, Map<String, Object> details) {
        super(message);
        this.status = status;
        this.code = code;
        this.fieldErrors = Map.copyOf(fieldErrors);
        this.details = Map.copyOf(details);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }

    public Map<String, Object> getDetails() {
        return details;
    }
}
