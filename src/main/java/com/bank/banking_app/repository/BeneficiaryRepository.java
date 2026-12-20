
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

    boolean existsByCustomer_CustomerIdAndAccountNumber(
        Long customerId,
        String accountNumber
    );

    List<Beneficiary>
        findByCustomer_CustomerIdOrderByBeneficiaryIdDesc(
            Long customerId
        );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT b FROM Beneficiary b
        WHERE b.beneficiaryId = :beneficiaryId
        """)
    Optional<Beneficiary> findByIdForUpdate(
        @Param("beneficiaryId") Long beneficiaryId
    );
}
