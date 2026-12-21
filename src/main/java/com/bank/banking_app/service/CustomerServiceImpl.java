package com.bank.banking_app.service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private static final Logger log = LoggerFactory.getLogger(CustomerServiceImpl.class);
    private final CustomerRepository customerRepository;
    private final CurrentUserService currentUserService;

    public CustomerServiceImpl(CustomerRepository customerRepository,
            CurrentUserService currentUserService) {
        this.customerRepository = customerRepository;
        this.currentUserService = currentUserService;
    }

    @Override
    public CustomerResponse createCustomer(CustomerRequest request) {
        throw new BusinessException("Use the customer registration API", HttpStatus.FORBIDDEN);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(Long id) {
        currentUserService.requireAdmin();
        return mapToResponse(findCustomer(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerResponse> getAllCustomers() {
        currentUserService.requireAdmin();
        return customerRepository.findAll().stream().map(this::mapToResponse).toList();
    }

    @Override
    public CustomerResponse updateCustomer(Long id, CustomerRequest request) {
        currentUserService.requireAdmin();
        Customer customer = findCustomer(id);
        if (!"ACTIVE".equals(customer.getStatus())) {
            throw new BusinessException("Customer is not active", HttpStatus.CONFLICT);
        }

        String email = request.getEmail().strip().toLowerCase(Locale.ROOT);
        boolean emailTaken = customerRepository.findByEmailIgnoreCase(email)
                .map(existing -> !existing.getCustomerId().equals(id)).orElse(false);

        if (emailTaken) {
            throw new BusinessException("Email already belongs to another customer",
                    HttpStatus.CONFLICT, "DUPLICATE_EMAIL", Map.of("email", "Email already registered"));
        }
        if (customerRepository.existsByPhoneAndCustomerIdNot(request.getPhone(), id)) {
            throw new BusinessException("Phone already belongs to another customer",
                    HttpStatus.CONFLICT, "DUPLICATE_PHONE", Map.of("phone", "Phone number already registered"));
        }

        customer.setFullName(request.getFullName());
        customer.setEmail(email);
        customer.setPhone(request.getPhone());
        customer.setAddress(request.getAddress());
        Customer updated = customerRepository.saveAndFlush(customer);
        log.info("Customer update flushed: customerId={}", id);
        return mapToResponse(updated);
    }

    @Override
    public void deleteCustomer(Long id) {
        currentUserService.requireAdmin();
        Customer customer = findCustomer(id);
        if ("ADMIN".equals(customer.getRole())) {
            throw new BusinessException(
                    "Administrator cannot be deactivated through this API", HttpStatus.FORBIDDEN);
        }
        if ("INACTIVE".equals(customer.getStatus()))
            return;
        customer.setStatus("INACTIVE");
        customerRepository.saveAndFlush(customer);
        log.info("Customer deactivation flushed: customerId={}", id);
    }

    private Customer findCustomer(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with ID: " + id));
    }

    private CustomerResponse mapToResponse(Customer customer) {
        return new CustomerResponse(customer.getCustomerId(), customer.getFullName(),
                customer.getEmail(), customer.getPhone(), customer.getAddress(),
                customer.getStatus(), customer.getCreatedAt());
    }
}
