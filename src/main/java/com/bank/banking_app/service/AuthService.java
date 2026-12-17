package com.bank.banking_app.service;

import com.bank.banking_app.dto.LoginRequest;
import com.bank.banking_app.dto.LoginResponse;
import com.bank.banking_app.dto.RegisterRequest;
import com.bank.banking_app.dto.RegisterResponse;

public interface AuthService {

    // Customer registration
    RegisterResponse register(RegisterRequest request);

    // Customer and Admin login
    LoginResponse login(LoginRequest request);
}