package com.bank.banking_app.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.repository.CustomerRepository;

@Service
public class CurrentUserService {
        private final CustomerRepository customerRepository;
        public CurrentUserService(
                CustomerRepository customerRepository) 
                {
                        this.customerRepository = customerRepository;
                }

        public Customer getCurrentCustomer() {

                Authentication authentication =
                        SecurityContextHolder.getContext()
                        .getAuthentication();

                if (!(authentication instanceof JwtAuthenticationToken jwt)
                || !authentication.isAuthenticated()) {

                throw new BusinessException(
                        "Authentication required",
                        HttpStatus.UNAUTHORIZED
                );
                }

                Long customerId;

                try {

                customerId = Long.valueOf(
                        jwt.getToken().getSubject()
                );

                } catch (NumberFormatException ex) {

                throw new BusinessException(
                        "Invalid authentication token",
                        HttpStatus.UNAUTHORIZED
                );
                }

                Customer customer = customerRepository
                .findById(customerId)
                .orElseThrow(() ->
                        new BusinessException(
                                "Invalid customer",
                                HttpStatus.UNAUTHORIZED
                        )
                );

                if (!"ACTIVE".equals(customer.getStatus())) {

                throw new BusinessException(
                        "Customer is not active",
                        HttpStatus.FORBIDDEN
                );
                }

                boolean validRole = jwt.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals(
                                "ROLE_" + customer.getRole()
                        )
                );

                if (!validRole) {

                throw new BusinessException(
                        "Customer permissions changed. Login again.",
                        HttpStatus.FORBIDDEN
                );
                }

                return customer;
        }

        public void validateCustomerAccess(Long customerId) {

                Customer currentCustomer = getCurrentCustomer();

                if ("ADMIN".equals(currentCustomer.getRole())) {
                return;
                }

                if (!"CUSTOMER".equals(currentCustomer.getRole())
                || !currentCustomer.getCustomerId()
                        .equals(customerId)) {

                throw new BusinessException(
                        "Access denied",
                        HttpStatus.FORBIDDEN
                );
                }
        }

        public void requireAdmin() {

        Customer customer = getCurrentCustomer();

        if (!"ADMIN".equals(customer.getRole())) {

                throw new BusinessException(
                        "Administrator access required",
                        HttpStatus.FORBIDDEN
                );
                }
        }
}
