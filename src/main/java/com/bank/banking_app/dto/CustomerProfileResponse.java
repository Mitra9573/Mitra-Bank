package com.bank.banking_app.dto;

public record CustomerProfileResponse(
                Long customerId,
                String fullName,
                String email,
                String phone,
                String address,
                String role,
                String status,
                boolean hasImage) {
}
