package com.bank.banking_app.validation;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {

    private PasswordPolicy() {}

    public static String violation(String password) {
        if (password == null || password.isBlank()) {
            return "Password is required";
        }
        if (password.codePointCount(0, password.length()) < 15) {
            return "Password must contain at least 15 characters";
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            return "Password must not exceed 72 UTF-8 bytes";
        }
        if (password.codePoints().anyMatch(Character::isISOControl)) {
            return "Password must not contain control characters";
        }
        if (!password.chars().anyMatch(c -> c >= 'A' && c <= 'Z')) {
            return "Password must contain an uppercase letter";
        }
        if (!password.chars().anyMatch(c -> c >= 'a' && c <= 'z')) {
            return "Password must contain a lowercase letter";
        }
        if (!password.chars().anyMatch(c -> c >= '0' && c <= '9')) {
            return "Password must contain a number";
        }
        if (!password.chars().anyMatch(c ->
                c >= 33 && c <= 126 && !Character.isLetterOrDigit(c))) {
            return "Password must contain a special character";
        }
        return null;
    }
}
