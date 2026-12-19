
package com.bank.banking_app.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.bank.banking_app.entity.BankTransaction;

@Repository
public interface TransactionRepository
        extends JpaRepository<BankTransaction, Long> {

    @EntityGraph(attributePaths = {
            "fromAccount",
            "fromAccount.customer",
            "toAccount",
            "toAccount.customer"
    })
    @Query("""
        SELECT t FROM BankTransaction t
        WHERE (
            t.fromAccount.customer.customerId = :customerId
            OR
            t.toAccount.customer.customerId = :customerId
        )
        AND (
            :direction = 'ALL'
            OR (
                :direction = 'DEBIT'
                AND t.fromAccount.customer.customerId = :customerId
            )
            OR (
                :direction = 'CREDIT'
                AND t.toAccount.customer.customerId = :customerId
            )
        )
        AND (
            :status = 'ALL'
            OR t.status = :status
        )
        AND t.createdAt >= :fromDate
        AND t.createdAt < :toDate
        """)
    Page<BankTransaction> findCustomerTransactions(

            @Param("customerId") Long customerId,

            @Param("direction") String direction,

            @Param("status") String status,

            @Param("fromDate") LocalDateTime fromDate,

            @Param("toDate") LocalDateTime toDate,

            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "fromAccount",
            "fromAccount.customer",
            "toAccount",
            "toAccount.customer"
    })
    @Query("""
        SELECT t FROM BankTransaction t
        WHERE t.transactionId = :transactionId
        AND (
            t.fromAccount.customer.customerId = :customerId
            OR
            t.toAccount.customer.customerId = :customerId
        )
        """)
    Optional<BankTransaction> findOwnedTransaction(

            @Param("transactionId") Long transactionId,

            @Param("customerId") Long customerId
    );
}
