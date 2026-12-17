package com.bank.banking_app.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.bank.banking_app.entity.Account;

import jakarta.persistence.LockModeType;

@Repository
public interface AccountRepository
        extends JpaRepository<Account, Long> {

    // 1. Find account using account number
    Optional<Account> findByAccountNumber(
            String accountNumber
    );

    // 2. Find all accounts belonging to a customer
    List<Account> findByCustomer_CustomerId(
            Long customerId
    );

    // 3. Check whether account number already exists
    boolean existsByAccountNumber(
            String accountNumber
    );

    // 4. Find accounts based on status
    List<Account> findByStatus(
            String status
    );

    // 5. Find and lock account during fund transfer
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a FROM Account a
            WHERE a.accountId = :accountId
            """)
    Optional<Account> findByIdForUpdate(
            @Param("accountId") Long accountId
    );

    // 6. Find only account ID using account number
    // Used during fund transfer before locking accounts
    @Query("""
            SELECT a.accountId
            FROM Account a
            WHERE a.accountNumber = :accountNumber
            """)
    Optional<Long> findAccountIdByAccountNumber(
            @Param("accountNumber") String accountNumber
    );
}