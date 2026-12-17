package com.bank.banking_app.dto;

public record LoginResponse(

    Long customerId,

    String fullName,

    String email,

    String role,

    String accessToken,

    String tokenType,

    long expiresIn,

    String message

) {}
