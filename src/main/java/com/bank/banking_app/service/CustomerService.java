package com.bank.banking_app.service;

import java.util.List;

import com.bank.banking_app.dto.CustomerRequest;
import com.bank.banking_app.dto.CustomerResponse;

public interface CustomerService {

    CustomerResponse createCustomer(CustomerRequest request);

    CustomerResponse getCustomerById(Long id);

    List<CustomerResponse> getAllCustomers();

    CustomerResponse updateCustomer(
            Long id, CustomerRequest request);

    void deleteCustomer(Long id);
}
