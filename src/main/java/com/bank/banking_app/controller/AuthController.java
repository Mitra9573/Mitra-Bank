package com.bank.banking_app.controller;

import com.bank.banking_app.dto.LoginRequest;
import com.bank.banking_app.dto.LoginResponse;
import com.bank.banking_app.dto.RegisterResponse;
import com.bank.banking_app.dto.RegistrationOtpRequest;
import com.bank.banking_app.service.AuthService;
import com.bank.banking_app.service.RegistrationOtpService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final RegistrationOtpService registrationOtpService;

    public AuthController(AuthService authService,
            RegistrationOtpService registrationOtpService) {
        this.authService = authService;
        this.registrationOtpService = registrationOtpService;
    }

    // IMPORTANT: do not retain a second public endpoint that calls
    // authService.register directly without proof of email ownership.
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(
            @Valid @RequestBody RegistrationOtpRequest.Completion request,
            HttpServletRequest servletRequest) {
        return registrationOtpService.register(request, servletRequest.getRemoteAddr());
    }

    @PostMapping("/login")
    @ResponseStatus(HttpStatus.OK)
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
