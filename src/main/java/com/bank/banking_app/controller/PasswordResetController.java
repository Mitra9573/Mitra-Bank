package com.bank.banking_app.controller;

import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.bank.banking_app.dto.ForgotPasswordRequest;
import com.bank.banking_app.dto.ResetPasswordRequest;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.service.PasswordResetMailService;
import com.bank.banking_app.service.PasswordResetRateLimiter;
import com.bank.banking_app.service.PasswordResetStore;

@RestController
@RequestMapping("/api/auth")
public class PasswordResetController {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetController.class);
    private final PasswordResetStore store;
    private final PasswordResetMailService mail;
    private final PasswordResetRateLimiter limiter;
    private final Executor executor;

    public PasswordResetController(PasswordResetStore store,
            PasswordResetMailService mail, PasswordResetRateLimiter limiter,
            @Qualifier("passwordResetExecutor") Executor executor) {
        this.store = store;
        this.mail = mail;
        this.limiter = limiter;
        this.executor = executor;
    }

    // Preserve the existing reset-link contract, pending review of the actual store.
    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgot(
            @Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest http) {
        requireAllowance("forgot:" + http.getRemoteAddr(), 5, 60);
        try {
            executor.execute(() -> {
                try {
                    store.issue(request.email()).ifPresent(mail::sendResetLink);
                } catch (RuntimeException ex) {
                    log.warn("Password reset request processing failed: {}",
                            ex.getClass().getSimpleName());
                }
            });
        } catch (RejectedExecutionException ex) {
            throw new BusinessException("Please try again later", HttpStatus.SERVICE_UNAVAILABLE);
        }
        return ResponseEntity.accepted().body(Map.of("message",
                "If your email belongs to an eligible account, a reset link will be sent."));
    }

    @PostMapping("/reset-password")
    public Map<String, String> reset(
            @Valid @RequestBody ResetPasswordRequest request, HttpServletRequest http) {
        requireAllowance("reset:" + http.getRemoteAddr(), 10, 60);
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new BusinessException("Passwords do not match", HttpStatus.BAD_REQUEST,
                    "PASSWORD_MISMATCH", Map.of("confirmPassword", "Passwords do not match"));
        }
        String email = store.redeem(request);
        try {
            executor.execute(() -> {
                try {
                    mail.sendPasswordChanged(email);
                } catch (RuntimeException ex) {
                    log.warn("Password change notification failed: {}", ex.getClass().getSimpleName());
                }
            });
        } catch (RejectedExecutionException ex) {
            log.warn("Password change notification queue is full");
        }
        return Map.of("message", "Password changed successfully. Please log in again.");
    }

    private void requireAllowance(String key, int limit, long seconds) {
        if (!limiter.allow(key, limit, seconds)) {
            throw new BusinessException("Too many requests. Please wait a minute and try again.",
                    HttpStatus.TOO_MANY_REQUESTS);
        }
    }
}
