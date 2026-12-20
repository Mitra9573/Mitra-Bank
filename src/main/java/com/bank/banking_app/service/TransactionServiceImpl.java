
package com.bank.banking_app.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.TransactionPageResponse;
import com.bank.banking_app.dto.TransactionResponse;
import com.bank.banking_app.entity.BankTransaction;
import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.exception.ResourceNotFoundException;
import com.bank.banking_app.repository.TransactionRepository;
import com.bank.banking_app.security.CurrentUserService;

@Service
@Transactional(readOnly = true)
public class TransactionServiceImpl implements TransactionService {

    private final TransactionRepository transactionRepository;
    private final CurrentUserService currentUserService;

    public TransactionServiceImpl(
            TransactionRepository transactionRepository,
            CurrentUserService currentUserService) {

        this.transactionRepository = transactionRepository;
        this.currentUserService = currentUserService;
    }

    @Override
    public TransactionPageResponse getTransactions(
            String direction,
            String status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size) {

        Long customerId = getCurrentCustomerId();

        if (direction == null || status == null) {
            throw new BusinessException(
                    "Direction and status are required",
                    HttpStatus.BAD_REQUEST
            );
        }

        direction = direction.toUpperCase(Locale.ROOT);
        status = status.toUpperCase(Locale.ROOT);

        if (!Set.of("ALL", "DEBIT", "CREDIT").contains(direction)) {
            throw new BusinessException(
                    "Invalid transaction direction",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (!Set.of(
                "ALL", "SUCCESS", "FAILED", "PENDING", "REVERSED"
        ).contains(status)) {
            throw new BusinessException(
                    "Invalid transaction status",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (page < 0 || size < 1 || size > 100) {
            throw new BusinessException(
                    "Invalid page or size. Maximum size is 100",
                    HttpStatus.BAD_REQUEST
            );
        }

        LocalDate minimumDate = LocalDate.of(1900, 1, 1);
        LocalDate maximumDate = LocalDate.of(9999, 12, 30);

        LocalDate start = fromDate == null
                ? minimumDate : fromDate;

        LocalDate end = toDate == null
                ? maximumDate : toDate;

        if (start.isBefore(minimumDate)
                || end.isAfter(maximumDate)
                || start.isAfter(end)) {

            throw new BusinessException(
                    "Invalid transaction date range",
                    HttpStatus.BAD_REQUEST
            );
        }

        LocalDateTime startDate = start.atStartOfDay();
        LocalDateTime endDate = end.plusDays(1).atStartOfDay();

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("transactionId")
                )
        );

        Page<BankTransaction> result =
                transactionRepository.findCustomerTransactions(
                        customerId,
                        direction,
                        status,
                        startDate,
                        endDate,
                        pageable
                );

        List<TransactionResponse> transactions =
                result.getContent()
                        .stream()
                        .map(t -> mapToResponse(t, customerId))
                        .toList();

        return new TransactionPageResponse(
                transactions,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast()
        );
    }

    @Override
    public TransactionResponse getTransactionById(
            Long transactionId) {

        Long customerId = getCurrentCustomerId();

        BankTransaction transaction =
                transactionRepository.findOwnedTransaction(
                        transactionId,
                        customerId
                ).orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Transaction not found"
                        )
                );

        return mapToResponse(transaction, customerId);
    }

    private Long getCurrentCustomerId() {

        Customer customer =
                currentUserService.getCurrentCustomer();

        if (!"CUSTOMER".equals(customer.getRole())
                || !"ACTIVE".equals(customer.getStatus())) {

            throw new BusinessException(
                    "Access denied",
                    HttpStatus.FORBIDDEN
            );
        }

        return customer.getCustomerId();
    }

    private TransactionResponse mapToResponse(
            BankTransaction transaction,
            Long customerId) {

        var fromAccount = transaction.getFromAccount();
        var toAccount = transaction.getToAccount();

        var senderCustomer = fromAccount.getCustomer();
        var receiverCustomer = toAccount.getCustomer();

        String senderName = senderCustomer.getFullName();
        String receiverName = receiverCustomer.getFullName();

        boolean senderOwned =
                senderCustomer.getCustomerId().equals(customerId);

        boolean receiverOwned =
                receiverCustomer.getCustomerId().equals(customerId);

        String direction;

        if (senderOwned && receiverOwned) {
            direction = "INTERNAL";
        } else if (senderOwned) {
            direction = "DEBIT";
        } else if (receiverOwned) {
            direction = "CREDIT";
        } else {
            throw new BusinessException(
                    "Access denied",
                    HttpStatus.FORBIDDEN
            );
        }

        return new TransactionResponse(
                transaction.getTransactionId(),
                transaction.getReferenceNumber(),
                senderName,
                receiverName,
                fromAccount.getAccountId(),
                toAccount.getAccountId(),
                transaction.getAmount(),
                direction,
                transaction.getTransactionType(),
                transaction.getStatus(),
                transaction.getReason(),
                transaction.getCreatedAt()
        );
    }
}
