package com.bank.banking_app.service;

import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.CustomerRequest;
import com.bank.banking_app.dto.CustomerResponse;

import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.repository.CustomerRepository;

import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.exception.ResourceNotFoundException;

import com.bank.banking_app.security.CurrentUserService;

@Service
@Transactional
public class CustomerServiceImpl implements CustomerService {

    // Logger
    private static final Logger log =
            LoggerFactory.getLogger(CustomerServiceImpl.class);

    // Dependencies
    private final CustomerRepository customerRepository;

    private final CurrentUserService currentUserService;

    // Constructor Injection
    public CustomerServiceImpl(
            CustomerRepository customerRepository,
            CurrentUserService currentUserService) {

        this.customerRepository = customerRepository;
        this.currentUserService = currentUserService;
    }

    // ==========================================
    // 1. DISABLE OLD CUSTOMER CREATION API
    // ==========================================

    @Override
    public CustomerResponse createCustomer(
            CustomerRequest request) {

        throw new BusinessException(
            "Use the customer registration API",
            HttpStatus.FORBIDDEN
        );
    }

    // ==========================================
    // 2. GET CUSTOMER BY ID - ADMIN ONLY
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(Long id) {

        // Validate administrator
        currentUserService.requireAdmin();

        log.debug(
            "Fetching customer details: customerId={}",
            id
        );

        Customer customer = findCustomer(id);

        return mapToResponse(customer);
    }

    // ==========================================
    // 3. GET ALL CUSTOMERS - ADMIN ONLY
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public List<CustomerResponse> getAllCustomers() {

        // Validate administrator
        currentUserService.requireAdmin();

        log.debug("Fetching all customers");

        return customerRepository
                .findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // ==========================================
    // 4. UPDATE CUSTOMER - ADMIN ONLY
    // ==========================================

    @Override
    public CustomerResponse updateCustomer(
            Long id,
            CustomerRequest request) {

        // Validate administrator
        currentUserService.requireAdmin();

        // Step 1: Find customer
        Customer customer = findCustomer(id);

        // Step 2: Validate customer status
        if (!"ACTIVE".equals(customer.getStatus())) {

            throw new BusinessException(
                "Customer is not active",
                HttpStatus.CONFLICT
            );
        }

        // Step 3: Normalize email
        String email = request.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        // Step 4: Check duplicate email
        boolean emailBelongsToAnotherCustomer =
                customerRepository
                    .findByEmailIgnoreCase(email)
                    .map(existingCustomer ->
                        !existingCustomer.getCustomerId()
                            .equals(id))
                    .orElse(false);

        if (emailBelongsToAnotherCustomer) {

            throw new BusinessException(
                "Email already belongs to another customer",
                HttpStatus.CONFLICT
            );
        }

        // Step 5: Update customer details
        customer.setFullName(
            request.getFullName()
        );

        customer.setEmail(email);

        customer.setPhone(
            request.getPhone()
        );

        customer.setAddress(
            request.getAddress()
        );

        // Step 6: Save customer
        Customer updatedCustomer =
                customerRepository.saveAndFlush(customer);

        log.info(
            "Customer update flushed: customerId={}",
            id
        );

        // Step 7: Return response DTO
        return mapToResponse(updatedCustomer);
    }

    // ==========================================
    // 5. SOFT DELETE CUSTOMER - ADMIN ONLY
    // ==========================================

    @Override
    public void deleteCustomer(Long id) {

        // Validate administrator
        currentUserService.requireAdmin();

        Customer customer = findCustomer(id);

        // Prevent administrator deactivation
        if ("ADMIN".equals(customer.getRole())) {

            throw new BusinessException(
                "Administrator cannot be deactivated through this API",
                HttpStatus.FORBIDDEN
            );
        }

        // Already inactive
        if ("INACTIVE".equals(customer.getStatus())) {

            return;
        }

        // Soft delete
        customer.setStatus("INACTIVE");

        customerRepository.saveAndFlush(customer);

        log.info(
            "Customer deactivation flushed: customerId={}",
            id
        );
    }

    // ==========================================
    // 6. FIND CUSTOMER - COMMON METHOD
    // ==========================================

    private Customer findCustomer(Long id) {

        return customerRepository
                .findById(id)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "Customer not found with ID: " + id
                    )
                );
    }

    // ==========================================
    // 7. CONVERT ENTITY TO RESPONSE DTO
    // ==========================================

    private CustomerResponse mapToResponse(
            Customer customer) {

        return new CustomerResponse(
            customer.getCustomerId(),
            customer.getFullName(),
            customer.getEmail(),
            customer.getPhone(),
            customer.getAddress(),
            customer.getStatus(),
            customer.getCreatedAt()
        );
    }
}