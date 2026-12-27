package com.bank.banking_app.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.TransferRequest;
import com.bank.banking_app.dto.TransferResponse;
import com.bank.banking_app.entity.Account;
import com.bank.banking_app.entity.BankTransaction;
import com.bank.banking_app.entity.Beneficiary;
import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.entity.LedgerEntry;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.exception.InsufficientBalanceException;
import com.bank.banking_app.exception.ResourceNotFoundException;
import com.bank.banking_app.notification.TransactionNotificationOutbox;
import com.bank.banking_app.notification.PushAlertService;
import com.bank.banking_app.repository.AccountRepository;
import com.bank.banking_app.repository.BeneficiaryRepository;
import com.bank.banking_app.repository.LedgerEntryRepository;
import com.bank.banking_app.repository.TransactionRepository;
import com.bank.banking_app.security.CurrentUserService;

@Service
public class PaymentServiceImpl implements PaymentService {

        private static final Logger log = LoggerFactory.getLogger(PaymentServiceImpl.class);

        private static final int MAX_REASON_LENGTH = 255;

        // Dependencies
        private final AccountRepository accountRepository;
        private final BeneficiaryRepository beneficiaryRepository;
        private final TransactionRepository transactionRepository;
        private final LedgerEntryRepository ledgerEntryRepository;
        private final CurrentUserService currentUserService;
        private final AuditService auditService;
        private final TransactionNotificationOutbox notificationOutbox;
        private final PushAlertService pushAlerts;

        // Constructor injection
        public PaymentServiceImpl(
                        AccountRepository accountRepository,
                        BeneficiaryRepository beneficiaryRepository,
                        TransactionRepository transactionRepository,
                        LedgerEntryRepository ledgerEntryRepository,
                        CurrentUserService currentUserService,
                        AuditService auditService,
                        TransactionNotificationOutbox notificationOutbox, PushAlertService pushAlerts) {

                this.accountRepository = accountRepository;
                this.beneficiaryRepository = beneficiaryRepository;
                this.transactionRepository = transactionRepository;
                this.ledgerEntryRepository = ledgerEntryRepository;
                this.currentUserService = currentUserService;
                this.auditService = auditService;
                this.notificationOutbox = notificationOutbox;
                this.pushAlerts = pushAlerts;
        }

        // ==========================================
        // FUND TRANSFER
        // ==========================================

        @Override
        @Transactional(rollbackFor = Exception.class)
        public TransferResponse transferFunds(TransferRequest request) {

                log.debug("Transfer reached PaymentServiceImpl");

                // 1. Get authenticated customer

                Customer customer = currentUserService.getCurrentCustomer();

                Long customerId = customer.getCustomerId();

                if (!"CUSTOMER".equals(customer.getRole())) {
                        log.debug("Transfer rejected: customer role required");

                        throw new BusinessException(
                                        "Only customers can transfer funds",
                                        HttpStatus.FORBIDDEN);
                }

                if (!"ACTIVE".equals(customer.getStatus())) {
                        throw new BusinessException(
                                        "Customer is not active", HttpStatus.FORBIDDEN);
                }

                // 2. Validate amount

                BigDecimal amount = request.amount();

                if (amount == null
                                || amount.compareTo(BigDecimal.ZERO) <= 0
                                || amount.scale() > 2
                                || amount.compareTo(
                                                new BigDecimal("9999999999999.99")) > 0) {

                        throw new BusinessException(
                                        "Invalid transfer amount",
                                        HttpStatus.BAD_REQUEST);
                }

                amount = amount.setScale(2, RoundingMode.UNNECESSARY);

                // Defensive validation for internal callers as well as HTTP callers.
                if (request.fromAccountId() == null || request.fromAccountId() <= 0
                                || request.beneficiaryId() == null || request.beneficiaryId() <= 0) {

                        throw new BusinessException(
                                        "Invalid transfer request", HttpStatus.BAD_REQUEST);
                }

                // Reason is required by the request DTO; enforce it for internal callers too.
                String reason = request.reason() == null
                                ? null
                                : request.reason().trim();

                if (reason == null || reason.isEmpty()) {
                        throw new BusinessException("Transaction reason is required",
                                        HttpStatus.BAD_REQUEST);
                }

                if (reason != null && reason.length() > MAX_REASON_LENGTH) {
                        throw new BusinessException(
                                        "Reason must be 255 characters or fewer",
                                        HttpStatus.BAD_REQUEST);
                }

                // 3. Validate and lock beneficiary

                Beneficiary beneficiary = beneficiaryRepository
                                .findByIdForUpdate(request.beneficiaryId())
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Beneficiary not found"));

                if (!beneficiary.getCustomer()
                                .getCustomerId().equals(customerId)) {
                        log.debug("Transfer rejected: beneficiary ownership mismatch");
                        throw new BusinessException(
                                        "Unauthorized beneficiary access",
                                        HttpStatus.FORBIDDEN);
                }

                if (!"ACTIVE".equals(beneficiary.getStatus())) {

                        throw new BusinessException(
                                        "Beneficiary is not active",
                                        HttpStatus.CONFLICT);
                }

                // 4. Find receiver account ID
                // Retrieve only ID instead of Account entity

                Long receiverId = accountRepository
                                .findAccountIdByAccountNumber(
                                                beneficiary.getAccountNumber())
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Receiver account not found"));

                Long senderId = request.fromAccountId();

                // 5. Prevent transfer to the same account

                if (senderId.equals(receiverId)) {

                        throw new BusinessException(
                                        "Sender and receiver accounts cannot be same",
                                        HttpStatus.BAD_REQUEST);
                }

                // 6. Lock accounts in consistent ascending order
                // Reduces deadlock risk

                Long firstId = Math.min(senderId, receiverId);
                Long secondId = Math.max(senderId, receiverId);

                Account firstAccount = accountRepository
                                .findByIdForUpdate(firstId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Account not found"));

                Account secondAccount = accountRepository
                                .findByIdForUpdate(secondId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Account not found"));

                Account sender = senderId.equals(firstId)
                                ? firstAccount
                                : secondAccount;

                Account receiver = receiverId.equals(firstId)
                                ? firstAccount
                                : secondAccount;

                // 7. Prevent IDOR vulnerability
                // Verify sender account ownership

                if (!sender.getCustomer()
                                .getCustomerId().equals(customerId)) {
                        log.debug("Transfer rejected: sender ownership mismatch");
                        throw new BusinessException(
                                        "You do not own the sender account",
                                        HttpStatus.FORBIDDEN);
                }

                // 8. Validate account and customer status

                validateActiveAccount(sender);
                validateActiveAccount(receiver);

                // 9. Validate sufficient balance

                if (sender.getBalance().compareTo(amount) < 0) {

                        pushAlerts.afterDeclinedTransfer(customerId);
                        throw new InsufficientBalanceException(sender.getBalance(), amount);
                }

                BigDecimal receiverBalance = receiver.getBalance().add(amount);

                if (receiverBalance.compareTo(
                                new BigDecimal("9999999999999.99")) > 0) {

                        pushAlerts.afterDeclinedTransfer(customerId);
                        throw new BusinessException(
                                        "Receiver balance limit exceeded",
                                        HttpStatus.CONFLICT);
                }

                // 10. Capture sender balance before transfer

                BigDecimal oldSenderBalance = sender.getBalance();

                // 11. Debit sender account

                sender.setBalance(sender.getBalance().subtract(amount));

                // 12. Credit receiver account

                receiver.setBalance(receiverBalance);

                // 13. Create transaction record

                BankTransaction transaction = new BankTransaction();

                transaction.setReferenceNumber("TXN-" + UUID.randomUUID());
                transaction.setFromAccount(sender);
                transaction.setToAccount(receiver);
                transaction.setAmount(amount);
                transaction.setTransactionType("FUND_TRANSFER");
                transaction.setStatus("SUCCESS");
                transaction.setReason(reason);

                BankTransaction savedTransaction = transactionRepository.save(transaction);

                // 14. Create balanced ledger entries

                LedgerEntry debit = new LedgerEntry(
                                savedTransaction, sender, "DEBIT", amount);

                LedgerEntry credit = new LedgerEntry(
                                savedTransaction, receiver, "CREDIT", amount);

                ledgerEntryRepository.saveAll(List.of(debit, credit));

                // 15. Flush financial changes

                ledgerEntryRepository.flush();

                // 16. Store fund transfer audit log

                auditService.logFundTransfer(
                                customerId,
                                savedTransaction.getTransactionId(),
                                sender.getAccountId(),
                                receiver.getAccountId(),
                                amount,
                                oldSenderBalance,
                                sender.getBalance());

                // 17. Store notification event in the SAME database transaction.
                // No Kafka or HTTP calls on the payment request thread.
                notificationOutbox.enqueue(
                                savedTransaction.getTransactionId(),
                                sender.getBalance(),
                                receiver.getBalance());

                // 18. Return transfer response

                TransferResponse response = new TransferResponse(
                                savedTransaction.getTransactionId(),
                                savedTransaction.getReferenceNumber(),
                                sender.getAccountId(),
                                receiver.getAccountNumber(),
                                savedTransaction.getAmount(),
                                sender.getBalance(),
                                savedTransaction.getTransactionType(),
                                savedTransaction.getStatus(),
                                savedTransaction.getCreatedAt(),
                                "Fund transfer completed successfully");

                response.setReason(savedTransaction.getReason());

                return response;
        }

        // ==========================================
        // COMMON ACCOUNT VALIDATION
        // ==========================================

        private void validateActiveAccount(Account account) {

                if (!"ACTIVE".equals(account.getStatus())) {

                        throw new BusinessException(
                                        "Account is not active",
                                        HttpStatus.CONFLICT);
                }

                if (!"ACTIVE".equals(
                                account.getCustomer().getStatus())) {

                        throw new BusinessException(
                                        "Account customer is not active",
                                        HttpStatus.CONFLICT);
                }
        }
}
