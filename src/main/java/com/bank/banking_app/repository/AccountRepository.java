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
public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByAccountNumber(String accountNumber);

    List<Account> findByCustomer_CustomerId(Long customerId);

    boolean existsByAccountNumber(String accountNumber);

    List<Account> findByStatus(String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.accountId = :accountId")
    Optional<Account> findByIdForUpdate(@Param("accountId") Long accountId);

    @Query("SELECT a.accountId FROM Account a WHERE a.accountNumber = :accountNumber")
    Optional<Long> findAccountIdByAccountNumber(@Param("accountNumber") String accountNumber);

    // Select a scalar; do not load a potentially stale managed Customer before
    // locking.
    @Query("SELECT a.customer.email FROM Account a WHERE a.accountNumber = :accountNumber AND a.status = 'ACTIVE'")
    Optional<String> findActiveCustomerEmail(@Param("accountNumber") String accountNumber);
}
