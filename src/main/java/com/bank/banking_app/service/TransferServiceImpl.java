
package com.bank.banking_app.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.bank.banking_app.dto.TransferOptionsResponse;
import com.bank.banking_app.dto.TransferRequest;
import com.bank.banking_app.dto.TransferResponse;
import com.bank.banking_app.entity.Account;
import com.bank.banking_app.entity.Beneficiary;
import com.bank.banking_app.entity.BankTransaction;
import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.repository.AccountRepository;
import com.bank.banking_app.repository.BeneficiaryRepository;
import com.bank.banking_app.repository.CustomerRepository;
import com.bank.banking_app.repository.TransactionRepository;

@Service
public class TransferServiceImpl implements TransferService {

    private final AccountRepository accountRepository;
    private final BeneficiaryRepository beneficiaryRepository;
    private final TransactionRepository transactionRepository;
    private final CustomerRepository customerRepository;

    public TransferServiceImpl(
            AccountRepository accountRepository,
            BeneficiaryRepository beneficiaryRepository,
            TransactionRepository transactionRepository,
            CustomerRepository customerRepository) {

        this.accountRepository = accountRepository;
        this.beneficiaryRepository = beneficiaryRepository;
        this.transactionRepository = transactionRepository;
        this.customerRepository = customerRepository;
    }

    private Long getCurrentCustomerId() {

        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please login to continue"
            );
        }

        Customer customer = customerRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Customer not found"
                        )
                );

        return customer.getCustomerId();
    }

    @Override
    @Transactional(readOnly = true)
    public TransferOptionsResponse getTransferOptions() {

        Long customerId = getCurrentCustomerId();

        List<TransferOptionsResponse.AccountOption> accounts =
                accountRepository
                        .findByCustomer_CustomerId(customerId)
                        .stream()
                        .filter(a -> "ACTIVE".equalsIgnoreCase(
                                a.getStatus()))
                        .map(a ->
                                new TransferOptionsResponse.AccountOption(
                                        a.getAccountId(),
                                        a.getAccountNumber(),
                                        a.getAccountType(),
                                        a.getBalance()
                                )
                        )
                        .toList();

        List<TransferOptionsResponse.BeneficiaryOption> beneficiaries =
                beneficiaryRepository
                        .findByCustomer_CustomerIdOrderByBeneficiaryIdDesc(
                                customerId)
                        .stream()
                        .filter(b -> "ACTIVE".equalsIgnoreCase(
                                b.getStatus()))
                        .map(b ->
                                new TransferOptionsResponse.BeneficiaryOption(
                                        b.getBeneficiaryId(),
                                        b.getBeneficiaryName(),
                                        b.getAccountNumber(),
                                        b.getBankName()
                                )
                        )
                        .toList();

        return new TransferOptionsResponse(
                accounts,
                beneficiaries
        );
    }

    @Override
    @Transactional
    public TransferResponse transferMoney(TransferRequest request) {

        Long customerId = getCurrentCustomerId();

        if (request.amount() == null
                || request.amount().compareTo(BigDecimal.ZERO) <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Transfer amount must be greater than zero"
            );
        }

        if (request.reason() == null
                || request.reason().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Transaction reason is required"
            );
        }

        BigDecimal amount;

        try {
            amount = request.amount().setScale(
                    2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Amount cannot have more than two decimal places"
            );
        }

        Beneficiary beneficiary = beneficiaryRepository
                .findByIdForUpdate(request.beneficiaryId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Beneficiary not found"
                        )
                );

        if (!beneficiary.getCustomer()
                .getCustomerId().equals(customerId)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot use this beneficiary"
            );
        }

        if (!"ACTIVE".equalsIgnoreCase(
                beneficiary.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Beneficiary is inactive"
            );
        }

        Long receiverAccountId = accountRepository
                .findAccountIdByAccountNumber(
                        beneficiary.getAccountNumber())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Beneficiary account is not registered in Mitra Bank"
                        )
                );

        Long senderAccountId = request.fromAccountId();

        if (senderAccountId.equals(receiverAccountId)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot transfer money to the same account"
            );
        }

        List<Long> accountIds = new ArrayList<>(
                List.of(senderAccountId, receiverAccountId)
        );

        accountIds.sort(Comparator.naturalOrder());

        Account firstAccount = accountRepository
                .findByIdForUpdate(accountIds.get(0))
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Account not found"
                        )
                );

        Account secondAccount = accountRepository
                .findByIdForUpdate(accountIds.get(1))
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Account not found"
                        )
                );

        Account sender = firstAccount.getAccountId()
                .equals(senderAccountId)
                ? firstAccount : secondAccount;

        Account receiver = firstAccount.getAccountId()
                .equals(receiverAccountId)
                ? firstAccount : secondAccount;

        if (!sender.getCustomer()
                .getCustomerId().equals(customerId)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You do not own the source account"
            );
        }

        if (!"ACTIVE".equalsIgnoreCase(sender.getStatus())
                || !"ACTIVE".equalsIgnoreCase(receiver.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "One of the accounts is inactive"
            );
        }

        if (sender.getBalance().compareTo(amount) < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Insufficient balance"
            );
        }

        BigDecimal senderBalance =
                sender.getBalance().subtract(amount);

        BigDecimal receiverBalance =
                receiver.getBalance().add(amount);

        sender.setBalance(senderBalance);
        receiver.setBalance(receiverBalance);

        BankTransaction transaction = new BankTransaction();

        transaction.setReferenceNumber(
                "MITRA-" + UUID.randomUUID()
                        .toString().replace("-", "")
                        .substring(0, 20).toUpperCase()
        );

        transaction.setFromAccount(sender);
        transaction.setToAccount(receiver);
        transaction.setAmount(amount);
        transaction.setTransactionType("TRANSFER");
        transaction.setStatus("SUCCESS");
        transaction.setReason(request.reason().trim());

        BankTransaction savedTransaction =
                transactionRepository.saveAndFlush(transaction);

        accountRepository.flush();

        return new TransferResponse(
                savedTransaction.getTransactionId(),
                savedTransaction.getReferenceNumber(),
                savedTransaction.getStatus(),
                amount,
                senderBalance,
                receiverBalance,
                "Fund transfer completed successfully"
        );
    }
}
