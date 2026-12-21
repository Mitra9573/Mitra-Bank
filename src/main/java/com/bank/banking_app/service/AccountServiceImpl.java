
package com.bank.banking_app.service;

import java.math.BigDecimal;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.AccountRequest;
import com.bank.banking_app.dto.AccountResponse;
import com.bank.banking_app.dto.AccountStatusRequest;
import com.bank.banking_app.entity.Account;
import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.exception.ResourceNotFoundException;
import com.bank.banking_app.repository.AccountRepository;
import com.bank.banking_app.repository.CustomerRepository;
import com.bank.banking_app.security.CurrentUserService;

import jakarta.persistence.EntityManager;

@Service
@Transactional
public class AccountServiceImpl implements AccountService {

        private static final Logger log = LoggerFactory.getLogger(AccountServiceImpl.class);

        private static final BigDecimal INITIAL_BALANCE = new BigDecimal("500.00");

        private final AccountRepository accountRepository;
        private final CustomerRepository customerRepository;
        private final EntityManager entityManager;
        private final CurrentUserService currentUserService;

        public AccountServiceImpl(
                        AccountRepository accountRepository,
                        CustomerRepository customerRepository,
                        EntityManager entityManager,
                        CurrentUserService currentUserService) {

                this.accountRepository = accountRepository;
                this.customerRepository = customerRepository;
                this.entityManager = entityManager;
                this.currentUserService = currentUserService;
        }

        // 1. CREATE ACCOUNT - ADMIN ONLY

        @Override
        public AccountResponse createAccount(AccountRequest request) {

                currentUserService.requireAdmin();

                log.info("Creating account for customer ID: {}",
                                request.customerId());

                Customer customer = customerRepository
                                .findById(request.customerId())
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Customer not found with ID: "
                                                                + request.customerId()));

                if (!"ACTIVE".equals(customer.getStatus())) {
                        throw new BusinessException(
                                        "Customer is not active",
                                        HttpStatus.CONFLICT);
                }

                Account account = new Account();

                account.setCustomer(customer);
                account.setAccountNumber(generateAccountNumber());
                account.setAccountType(request.accountType());

                // Initial balance for every newly created account
                account.setBalance(INITIAL_BALANCE);

                account.setStatus("ACTIVE");

                Account savedAccount = accountRepository.saveAndFlush(account);

                log.info(
                                "Account created successfully. Account ID: {}, Customer ID: {}, Balance: {}",
                                savedAccount.getAccountId(),
                                customer.getCustomerId(),
                                savedAccount.getBalance());

                return mapToResponse(savedAccount);
        }

        // 2. GET ACCOUNT BY ID

        @Override
        @Transactional(readOnly = true)
        public AccountResponse getAccountById(Long accountId) {

                Account account = findAccount(accountId);

                currentUserService.validateCustomerAccess(
                                account.getCustomer().getCustomerId());

                return mapToResponse(account);
        }

        // 3. GET ALL CUSTOMER ACCOUNTS

        @Override
        @Transactional(readOnly = true)
        public List<AccountResponse> getCustomerAccounts(
                        Long customerId) {

                currentUserService.validateCustomerAccess(customerId);

                if (!customerRepository.existsById(customerId)) {
                        throw new ResourceNotFoundException(
                                        "Customer not found with ID: " + customerId);
                }

                return accountRepository
                                .findByCustomer_CustomerId(customerId)
                                .stream()
                                .map(this::mapToResponse)
                                .toList();
        }

        // 4. BALANCE ENQUIRY

        @Override
        @Transactional(readOnly = true)
        public BigDecimal getBalance(Long accountId) {

                Account account = findAccount(accountId);

                currentUserService.validateCustomerAccess(
                                account.getCustomer().getCustomerId());

                return account.getBalance();
        }

        // 5. UPDATE ACCOUNT STATUS - ADMIN ONLY

        @Override
        public AccountResponse updateAccountStatus(
                        Long accountId,
                        AccountStatusRequest request) {

                currentUserService.requireAdmin();

                Account account = findAccount(accountId);

                String currentStatus = account.getStatus();
                String newStatus = request.status();

                if (!"ACTIVE".equals(newStatus)
                                && !"BLOCKED".equals(newStatus)
                                && !"CLOSED".equals(newStatus)) {

                        throw new BusinessException(
                                        "Invalid account status",
                                        HttpStatus.BAD_REQUEST);
                }

                if (newStatus.equals(currentStatus)) {
                        return mapToResponse(account);
                }

                if ("CLOSED".equals(currentStatus)) {
                        throw new BusinessException(
                                        "Closed account cannot be modified",
                                        HttpStatus.CONFLICT);
                }

                if ("ACTIVE".equals(newStatus)) {

                        if (!"BLOCKED".equals(currentStatus)) {
                                throw new BusinessException(
                                                "Invalid account status transition",
                                                HttpStatus.CONFLICT);
                        }

                        if (!"ACTIVE".equals(
                                        account.getCustomer().getStatus())) {

                                throw new BusinessException(
                                                "Customer is not active",
                                                HttpStatus.CONFLICT);
                        }
                }

                if ("BLOCKED".equals(newStatus)
                                && !"ACTIVE".equals(currentStatus)) {

                        throw new BusinessException(
                                        "Only active accounts can be blocked",
                                        HttpStatus.CONFLICT);
                }

                if ("CLOSED".equals(newStatus)) {

                        if (!"ACTIVE".equals(currentStatus)) {
                                throw new BusinessException(
                                                "Only active accounts can be closed",
                                                HttpStatus.CONFLICT);
                        }

                        if (account.getBalance()
                                        .compareTo(BigDecimal.ZERO) != 0) {

                                throw new BusinessException(
                                                "Account balance must be zero before closure",
                                                HttpStatus.CONFLICT);
                        }
                }

                account.setStatus(newStatus);

                Account updatedAccount = accountRepository.saveAndFlush(account);

                log.info(
                                "Account status updated. Account ID: {}, Status: {}",
                                accountId,
                                newStatus);

                return mapToResponse(updatedAccount);
        }

        // 6. FIND ACCOUNT

        private Account findAccount(Long accountId) {

                return accountRepository
                                .findById(accountId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Account not found with ID: " + accountId));
        }

        // 7. GENERATE ACCOUNT NUMBER

        private String generateAccountNumber() {

                Number number = (Number) entityManager
                                .createNativeQuery(
                                                "SELECT nextval('account_number_seq')")
                                .getSingleResult();

                return number.toString();
        }

        // 8. ENTITY TO RESPONSE DTO

        private AccountResponse mapToResponse(Account account) {

                return new AccountResponse(
                                account.getAccountId(),
                                account.getCustomer().getCustomerId(),
                                account.getAccountNumber(),
                                account.getAccountType(),
                                account.getBalance(),
                                account.getStatus(),
                                account.getCreatedAt());
        }
}
