package com.bank.banking_app.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.repository.CustomerRepository;

@Service
public class CustomUserDetailsService
        implements UserDetailsService {

    private final CustomerRepository customerRepository;

    public CustomUserDetailsService(
            CustomerRepository customerRepository) {

        this.customerRepository = customerRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email)
            throws UsernameNotFoundException {

        Customer customer = customerRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() ->
                    new UsernameNotFoundException(
                        "Invalid credentials"
                    )
                );

        // Reject legacy customers without passwords
        if (customer.getPassword() == null
                || customer.getPassword().isBlank()) {

            throw new UsernameNotFoundException(
                "Invalid credentials"
            );
        }

        return User.builder()
                .username(customer.getEmail())
                .password(customer.getPassword())
                .roles(customer.getRole())
                .disabled(
                    !"ACTIVE".equals(customer.getStatus())
                )
                .build();
    }
}
