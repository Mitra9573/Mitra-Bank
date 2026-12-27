package com.bank.banking_app.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import com.bank.banking_app.notification.PushRegistrationService;

@RestController
@RequestMapping("/api/push")
public class PushNotificationController {
    private final PushRegistrationService registrations;

    public PushNotificationController(PushRegistrationService registrations) {
        this.registrations = registrations;
    }

    public record Registration(@NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{22}") String fid) {
        @Override
        public String toString() {
            return "Registration[redacted]";
        }
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void register(@Valid @RequestBody Registration body) {
        registrations.register(body.fid());
    }

    @PostMapping("/unregister")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unregister(@Valid @RequestBody Registration body) {
        registrations.unregister(body.fid());
    }

    @PostMapping("/unregister-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unregisterAll() {
        registrations.unregisterAll();
    }
}
