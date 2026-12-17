package com.bank.banking_app.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bank.banking_app.dto.TransactionPageResponse;
import com.bank.banking_app.dto.TransactionResponse;
import com.bank.banking_app.service.TransactionService;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(
            TransactionService transactionService) {

        this.transactionService = transactionService;
    }

    // Transaction history
    @GetMapping
    public TransactionPageResponse getTransactions(

            @RequestParam(defaultValue = "ALL")
            String direction,

            @RequestParam(defaultValue = "ALL")
            String status,

            @RequestParam(required = false)
            @DateTimeFormat(
                    iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,

            @RequestParam(required = false)
            @DateTimeFormat(
                    iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "10")
            int size) {

        return transactionService.getTransactions(
                direction,
                status,
                fromDate,
                toDate,
                page,
                size
        );
    }

    // Individual transaction details
    @GetMapping("/{transactionId}")
    public TransactionResponse getTransactionById(

            @PathVariable Long transactionId) {

        return transactionService
                .getTransactionById(transactionId);
    }
}
