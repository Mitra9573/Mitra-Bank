package com.bank.banking_app.dto;

public record IdempotencyRecord(

                String requestHash,

                String status,

                String response

) {
}
