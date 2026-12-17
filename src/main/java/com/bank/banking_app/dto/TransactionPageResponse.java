package com.bank.banking_app.dto;

import java.util.List;

public record TransactionPageResponse(

        List<TransactionResponse> transactions,

        int page,

        int size,

        long totalElements,

        int totalPages,

        boolean first,

        boolean last

) {}
