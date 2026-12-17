package com.bank.banking_app.dto;

import java.time.LocalDateTime;

public record CustomerResponse(
        Long customerId,
        String fullName,
        String email,
        String phone,
        String address,
        String status,
        LocalDateTime createdAt
) {}

