package com.bank.banking_app.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;
import com.bank.banking_app.entity.Customer;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {
        Optional<Customer> findByEmail(String email);

        boolean existsByEmail(String email);

        Optional<Customer> findByEmailIgnoreCase(String email);

        boolean existsByEmailIgnoreCase(String email);

        // A shared row lock prevents a reset from racing login/password verification.
        @Lock(LockModeType.PESSIMISTIC_READ)
        @Query("SELECT c FROM Customer c WHERE lower(c.email) = lower(:email)")
        Optional<Customer> findForLogin(@Param("email") String email);

        boolean existsByPhone(String phone);

        boolean existsByPhoneAndCustomerIdNot(String phone, Long customerId);
}
