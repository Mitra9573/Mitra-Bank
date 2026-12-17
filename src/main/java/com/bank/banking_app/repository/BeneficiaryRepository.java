package com.bank.banking_app.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.bank.banking_app.entity.Beneficiary;

import jakarta.persistence.LockModeType;

@Repository
public interface BeneficiaryRepository
        extends JpaRepository<Beneficiary, Long> {

    // 1. Check whether beneficiary already exists
    boolean existsByCustomer_CustomerIdAndAccountNumber(
            Long customerId,
            String accountNumber
    );

    // 2. Retrieve all beneficiaries belonging to a customer
    // Ordered by beneficiary ID in descending order
    List<Beneficiary>
        findByCustomer_CustomerIdOrderByBeneficiaryIdDesc(
            Long customerId
    );

    // 3. Find and lock beneficiary during fund transfer
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT b FROM Beneficiary b
            WHERE b.beneficiaryId = :beneficiaryId
            """)
    Optional<Beneficiary> findByIdForUpdate(
            @Param("beneficiaryId") Long beneficiaryId
    );
}