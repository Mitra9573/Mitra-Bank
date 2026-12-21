package com.bank.banking_app.controller;

import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.bank.banking_app.dto.*;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.service.*;

@RestController
@RequestMapping("/api/auth")
public class PasswordResetController {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetController.class);
    private final PasswordResetStore store;
    private final PasswordResetMailService mail;
    private final PasswordResetRateLimiter limiter;
    private final Executor executor;

    public PasswordResetController(PasswordResetStore store, PasswordResetMailService mail,
            PasswordResetRateLimiter limiter, @Qualifier("passwordResetExecutor") Executor executor) {
        this.store = store;
        this.mail = mail;
        this.limiter = limiter;
        this.executor = executor;
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgot(
            @Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest http) {
        requireAllowance("forgot:" + http.getRemoteAddr(), 5, 60);
        try {
            executor.execute(() -> {
                try {
                    store.issueOtp(request.email()).ifPresent(mail::sendOtp);
                } catch (RuntimeException ex) {
                    log.warn("Password reset issue failed: {}", ex.getClass().getSimpleName());
                }
            });
        } catch (RejectedExecutionException ex) {
            throw new BusinessException("Please try again later", HttpStatus.SERVICE_UNAVAILABLE);
        }
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(Map.of(
                "message", "If your email belongs to an eligible account, an OTP will be sent."));
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<VerifyOtpResponse> verify(
            @Valid @RequestBody VerifyOtpRequest request, HttpServletRequest http) {
        requireAllowance("verify:" + http.getRemoteAddr(), 10, 60);
        // Invalid attempt is committed by the separate store before returning the error.
        String token = store.verifyOtp(request.email(), request.otp()).orElseThrow(() ->
                new BusinessException("Invalid or expired OTP. Request a new code if needed.",
                        HttpStatus.BAD_REQUEST));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new VerifyOtpResponse(token, "OTP verified"));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> reset(
            @Valid @RequestBody ResetPasswordRequest request, HttpServletRequest http) {
        requireAllowance("reset:" + http.getRemoteAddr(), 10, 60);
        String email = store.redeem(request);
        try {
            executor.execute(() -> {
                try { mail.sendPasswordChanged(email); }
                catch (RuntimeException ex) {
                    log.warn("Password change mail failed: {}", ex.getClass().getSimpleName());
                }
            });
        } catch (RejectedExecutionException ex) {
            log.warn("Password change notification queue is full");
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of(
                "message", "Password changed successfully. Please log in again."));
    }

    private void requireAllowance(String key, int limit, long seconds) {
        if (!limiter.allow(key, limit, seconds)) {
            throw new BusinessException("Too many requests. Please wait a minute and try again.",
                    HttpStatus.TOO_MANY_REQUESTS);
        }
    }
}
