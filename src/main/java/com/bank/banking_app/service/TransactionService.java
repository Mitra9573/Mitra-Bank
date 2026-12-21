package com.bank.banking_app.service;

import java.time.LocalDate;

import com.bank.banking_app.dto.TransactionPageResponse;
import com.bank.banking_app.dto.TransactionResponse;

public interface TransactionService {

        TransactionPageResponse getTransactions(

                        String direction,

                        String status,

                        LocalDate fromDate,

                        LocalDate toDate,

                        int page,

                        int size);

        TransactionResponse getTransactionById(
                        Long transactionId);
}
