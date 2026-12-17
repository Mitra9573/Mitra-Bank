package com.bank.banking_app.dto;

public record IntegrityCheckResponse(

    String checkName,

    String status,

    long violationCount,

    String message

) {}
