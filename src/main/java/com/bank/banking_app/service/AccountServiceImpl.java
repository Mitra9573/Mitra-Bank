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

import com.bank.banking_app.repository.AccountRepository;
import com.bank.banking_app.repository.CustomerRepository;

import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.exception.ResourceNotFoundException;

import com.bank.banking_app.security.CurrentUserService;

import jakarta.persistence.EntityManager;

@Service
@Transactional
public class AccountServiceImpl implements AccountService {

    // Logger
    private static final Logger log =
            LoggerFactory.getLogger(AccountServiceImpl.class);

    // Dependencies
    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final EntityManager entityManager;

    // NEW: Current authenticated customer service
    private final CurrentUserService currentUserService;

    // Constructor Injection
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

    // ==========================================
    // 1. CREATE ACCOUNT - ADMIN ONLY
    // ==========================================

    @Override
    public AccountResponse createAccount(
            AccountRequest request) {

        // NEW: Only administrators can create accounts
        currentUserService.requireAdmin();

        log.debug(
            "Account creation requested: customerId={}",
            request.customerId()
        );

        // Step 1: Validate customer
        Customer customer = customerRepository
                .findById(request.customerId())
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "Customer not found with ID: "
                            + request.customerId()
                    ));

        // Step 2: Validate customer status
        if (!"ACTIVE".equals(customer.getStatus())) {

            log.warn(
                "Account creation rejected: customerId={}, status={}",
                request.customerId(),
                customer.getStatus()
            );

            throw new BusinessException(
                "Customer is not active",
                HttpStatus.CONFLICT
            );
        }

        // Step 3: Create account object
        Account account = new Account();

        account.setCustomer(customer);

        account.setAccountNumber(
            generateAccountNumber()
        );

        account.setAccountType(
            request.accountType()
        );

        account.setBalance(
            new BigDecimal("0.00")
        );

        account.setStatus("ACTIVE");

        // Step 4: Save account
        Account savedAccount =
                accountRepository.saveAndFlush(account);

        log.info(
            "Account creation flushed: accountId={}, customerId={}, accountType={}",
            savedAccount.getAccountId(),
            customer.getCustomerId(),
            savedAccount.getAccountType()
        );

        // Step 5: Return response DTO
        return mapToResponse(savedAccount);
    }

    // ==========================================
    // 2. GET ACCOUNT BY ID
    // ADMIN OR ACCOUNT OWNER
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public AccountResponse getAccountById(
            Long accountId) {

        log.debug(
            "Fetching account details: accountId={}",
            accountId
        );

        Account account = findAccount(accountId);

        // NEW: Validate account ownership
        currentUserService.validateCustomerAccess(
            account.getCustomer().getCustomerId()
        );

        return mapToResponse(account);
    }

    // ==========================================
    // 3. GET ALL CUSTOMER ACCOUNTS
    // ADMIN OR ACCOUNT OWNER
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public List<AccountResponse> getCustomerAccounts(
            Long customerId) {

        // NEW: Validate customer access
        currentUserService.validateCustomerAccess(
            customerId
        );

        log.debug(
            "Fetching customer accounts: customerId={}",
            customerId
        );

        // Validate customer existence
        if (!customerRepository.existsById(customerId)) {

            throw new ResourceNotFoundException(
                "Customer not found with ID: " + customerId
            );
        }

        return accountRepository
                .findByCustomer_CustomerId(customerId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // ==========================================
    // 4. BALANCE ENQUIRY
    // ADMIN OR ACCOUNT OWNER
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getBalance(Long accountId) {

        log.debug(
            "Balance enquiry requested: accountId={}",
            accountId
        );

        Account account = findAccount(accountId);

        // NEW: Validate account ownership
        currentUserService.validateCustomerAccess(
            account.getCustomer().getCustomerId()
        );

        return account.getBalance();
    }

    // ==========================================
    // 5. UPDATE ACCOUNT STATUS - ADMIN ONLY
    // ==========================================

    @Override
    @Transactional
    public AccountResponse updateAccountStatus(
            Long accountId,
            AccountStatusRequest request) {

        // NEW: Only administrators can update status
        currentUserService.requireAdmin();

        // Step 1: Find account
        Account account = findAccount(accountId);

        // Step 2: Get current and requested status
        String currentStatus = account.getStatus();

        String newStatus = request.status();

        log.debug(
            "Account status update requested: accountId={}, oldStatus={}, newStatus={}",
            accountId,
            currentStatus,
            newStatus
        );

        // Step 3: Validate requested status
        if (!"ACTIVE".equals(newStatus)
                && !"BLOCKED".equals(newStatus)
                && !"CLOSED".equals(newStatus)) {

            throw new BusinessException(
                "Invalid account status",
                HttpStatus.BAD_REQUEST
            );
        }

        // Step 4: Same status - no update required
        if (newStatus.equals(currentStatus)) {

            log.debug(
                "Account already has requested status: accountId={}, status={}",
                accountId,
                currentStatus
            );

            return mapToResponse(account);
        }

        // Step 5: Prevent modification of closed accounts
        if ("CLOSED".equals(currentStatus)) {

            log.warn(
                "Status update rejected for closed account: accountId={}",
                accountId
            );

            throw new BusinessException(
                "Closed account cannot be modified",
                HttpStatus.CONFLICT
            );
        }

        // Step 6: Validate account activation
        if ("ACTIVE".equals(newStatus)) {

            if (!"BLOCKED".equals(currentStatus)) {

                throw new BusinessException(
                    "Invalid account status transition",
                    HttpStatus.CONFLICT
                );
            }

            if (!"ACTIVE".equals(
                    account.getCustomer().getStatus())) {

                throw new BusinessException(
                    "Customer is not active",
                    HttpStatus.CONFLICT
                );
            }
        }

        // Step 7: Validate account blocking
        if ("BLOCKED".equals(newStatus)
                && !"ACTIVE".equals(currentStatus)) {

            throw new BusinessException(
                "Only active accounts can be blocked",
                HttpStatus.CONFLICT
            );
        }

        // Step 8: Validate account closure
        if ("CLOSED".equals(newStatus)) {

            if (!"ACTIVE".equals(currentStatus)) {

                throw new BusinessException(
                    "Only active accounts can be closed",
                    HttpStatus.CONFLICT
                );
            }

            // Account balance must be zero
            if (account.getBalance()
                    .compareTo(BigDecimal.ZERO) != 0) {

                log.warn(
                    "Account closure rejected due to nonzero balance: accountId={}",
                    accountId
                );

                throw new BusinessException(
                    "Account balance must be zero before closure",
                    HttpStatus.CONFLICT
                );
            }
        }

        // Step 9: Update account status
        account.setStatus(newStatus);

        // Step 10: Save and flush changes
        Account updatedAccount =
                accountRepository.saveAndFlush(account);

        // Step 11: Log the status update
        log.info(
            "Account status update flushed: accountId={}, oldStatus={}, newStatus={}",
            accountId,
            currentStatus,
            newStatus
        );

        // Step 12: Return response DTO
        return mapToResponse(updatedAccount);
    }

    // ==========================================
    // 6. FIND ACCOUNT - COMMON METHOD
    // ==========================================

    private Account findAccount(Long accountId) {

        return accountRepository
                .findById(accountId)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "Account not found with ID: "
                            + accountId
                    ));
    }

    // ==========================================
    // 7. GENERATE UNIQUE ACCOUNT NUMBER
    // ==========================================

    private String generateAccountNumber() {

        Number number = (Number) entityManager
                .createNativeQuery(
                    "SELECT nextval('account_number_seq')"
                )
                .getSingleResult();

        return number.toString();
    }

    // ==========================================
    // 8. CONVERT ENTITY TO RESPONSE DTO
    // ==========================================

    private AccountResponse mapToResponse(
            Account account) {

        return new AccountResponse(
            account.getAccountId(),
            account.getCustomer().getCustomerId(),
            account.getAccountNumber(),
            account.getAccountType(),
            account.getBalance(),
            account.getStatus(),
            account.getCreatedAt()
        );
    }
}