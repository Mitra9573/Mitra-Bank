
package com.bank.banking_app.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.bank.banking_app.dto.AccountRequest;
import com.bank.banking_app.dto.AccountResponse;
import com.bank.banking_app.dto.AccountStatusRequest;
import com.bank.banking_app.service.AccountService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    // 1. Create account - Admin only

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse createAccount(
            @Valid @RequestBody AccountRequest request) {

        return accountService.createAccount(request);
    }

    // 2. Update account status - Admin only

    @PatchMapping("/{accountId}/status")
    public AccountResponse updateAccountStatus(
            @PathVariable Long accountId,
            @Valid @RequestBody AccountStatusRequest request) {

        return accountService.updateAccountStatus(
                accountId, request);
    }

    // 3. Get account details

    @GetMapping("/{accountId}")
    public AccountResponse getAccountById(
            @PathVariable Long accountId) {

        return accountService.getAccountById(accountId);
    }

    // 4. Get all accounts of a customer

    @GetMapping("/customer/{customerId}")
    public List<AccountResponse> getCustomerAccounts(
            @PathVariable Long customerId) {

        return accountService.getCustomerAccounts(customerId);
    }

    // 5. Balance enquiry

    @GetMapping("/{accountId}/balance")
    public Map<String, BigDecimal> getBalance(
            @PathVariable Long accountId) {

        return Map.of(
                "balance",
                accountService.getBalance(accountId));
    }
}
