package com.bank.banking_app.service;

import com.bank.banking_app.dto.LoginRequest;
import com.bank.banking_app.dto.LoginResponse;
import com.bank.banking_app.dto.RegisterRequest;
import com.bank.banking_app.dto.RegisterResponse;

public interface AuthService {
    RegisterResponse register(RegisterRequest request);

    LoginResponse login(LoginRequest request);
}
