package com.bank.banking_app.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.bank.banking_app.dto.RegisterRequest;
import com.bank.banking_app.dto.RegisterResponse;
import com.bank.banking_app.dto.LoginRequest;
import com.bank.banking_app.dto.LoginResponse;

import com.bank.banking_app.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    // Constructor injection
    public AuthController(AuthService authService) {

        this.authService = authService;
    }

    // ==========================================
    // CUSTOMER REGISTRATION API
    // ==========================================

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(
            @Valid @RequestBody RegisterRequest request) {

        return authService.register(request);
    }

    // ==========================================
    // CUSTOMER LOGIN API
    // ==========================================

    @PostMapping("/login")
    @ResponseStatus(HttpStatus.OK)
    public LoginResponse login(
            @Valid @RequestBody LoginRequest request) {

        return authService.login(request);
    }
}