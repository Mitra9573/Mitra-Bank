package com.bank.banking_app.dto;

public record ProfileImage(

        String fileName,
        String contentType,
        byte[] imageData

) {}