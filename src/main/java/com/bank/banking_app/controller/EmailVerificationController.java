package com.bank.banking_app.controller;

import com.bank.banking_app.notification.EmailVerificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile/email-verification")
@ConditionalOnProperty(name = "app.email-verification.enabled", havingValue = "true")
public class EmailVerificationController {
    private final EmailVerificationService service;

    public EmailVerificationController(EmailVerificationService service) {
        this.service = service;
    }

    public record ConfirmRequest(@NotBlank @Pattern(regexp = "[0-9]{6}") String otp) {
        @Override
        public String toString() {
            return "ConfirmRequest[redacted]";
        }
    }

    @GetMapping
    public EmailVerificationService.Status status() {
        return service.status();
    }

    @PostMapping("/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public EmailVerificationService.Status request() {
        return service.requestCode();
    }

    @PostMapping("/confirm")
    public EmailVerificationService.Status confirm(@Valid @RequestBody ConfirmRequest request) {
        return service.confirm(request.otp());
    }
}
