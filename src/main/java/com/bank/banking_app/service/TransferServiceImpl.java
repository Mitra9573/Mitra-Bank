package com.bank.banking_app.service;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bank.banking_app.dto.TransferOptionsResponse;
import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.repository.AccountRepository;
import com.bank.banking_app.repository.BeneficiaryRepository;
import com.bank.banking_app.security.CurrentUserService;

@Service
public class TransferServiceImpl implements TransferService {

        private final AccountRepository accountRepository;
        private final BeneficiaryRepository beneficiaryRepository;
        private final CurrentUserService currentUserService;

        public TransferServiceImpl(AccountRepository accountRepository,
                        BeneficiaryRepository beneficiaryRepository,
                        CurrentUserService currentUserService) {
                this.accountRepository = accountRepository;
                this.beneficiaryRepository = beneficiaryRepository;
                this.currentUserService = currentUserService;
        }

        private Long getCurrentCustomerId() {
                Customer customer = currentUserService.getCurrentCustomer();
                if (!"CUSTOMER".equals(customer.getRole())) {
                        throw new BusinessException("Customer access required", HttpStatus.FORBIDDEN);
                }
                return customer.getCustomerId();
        }

        @Override
        @Transactional(readOnly = true)
        public TransferOptionsResponse getTransferOptions() {

                Long customerId = getCurrentCustomerId();

                List<TransferOptionsResponse.AccountOption> accounts = accountRepository
                                .findByCustomer_CustomerId(customerId)
                                .stream()
                                .filter(a -> "ACTIVE".equalsIgnoreCase(
                                                a.getStatus()))
                                .map(a -> new TransferOptionsResponse.AccountOption(
                                                a.getAccountId(),
                                                a.getAccountNumber(),
                                                a.getAccountType(),
                                                a.getBalance()))
                                .toList();

                List<TransferOptionsResponse.BeneficiaryOption> beneficiaries = beneficiaryRepository
                                .findByCustomer_CustomerIdOrderByBeneficiaryIdDesc(
                                                customerId)
                                .stream()
                                .filter(b -> "ACTIVE".equalsIgnoreCase(
                                                b.getStatus()))
                                .map(b -> new TransferOptionsResponse.BeneficiaryOption(
                                                b.getBeneficiaryId(),
                                                b.getBeneficiaryName(),
                                                b.getAccountNumber(),
                                                b.getBankName()))
                                .toList();

                return new TransferOptionsResponse(
                                accounts,
                                beneficiaries);
        }

}
