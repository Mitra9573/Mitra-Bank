package com.bank.banking_app.dto;

public record RegisterResponse(

    Long customerId,
    String fullName,
    String email,
    String role,
    String status,
    String message

) {}
