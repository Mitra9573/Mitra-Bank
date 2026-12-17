package com.bank.banking_app.service;

import com.bank.banking_app.dto.AccountRequest;
import com.bank.banking_app.dto.AccountResponse;
import com.bank.banking_app.dto.AccountStatusRequest;

import java.math.BigDecimal;
import java.util.List;

public interface AccountService {

    AccountResponse createAccount(
        AccountRequest request
    );

    AccountResponse getAccountById(
        Long accountId
    );

    List<AccountResponse> getCustomerAccounts(
        Long customerId
    );

    BigDecimal getBalance(
        Long accountId
    );

    AccountResponse updateAccountStatus(
        Long accountId,
        AccountStatusRequest request
    );
}
