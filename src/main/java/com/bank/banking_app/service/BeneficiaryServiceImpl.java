package com.bank.banking_app.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bank.banking_app.dto.BeneficiaryRequest;
import com.bank.banking_app.dto.BeneficiaryResponse;
import com.bank.banking_app.dto.BeneficiaryStatusRequest;
import com.bank.banking_app.dto.BeneficiaryUpdateRequest;
import com.bank.banking_app.entity.Account;
import com.bank.banking_app.entity.Beneficiary;
import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.exception.ResourceNotFoundException;
import com.bank.banking_app.repository.AccountRepository;
import com.bank.banking_app.repository.BeneficiaryRepository;
import com.bank.banking_app.security.CurrentUserService;

@Service
@Transactional
public class BeneficiaryServiceImpl
                implements BeneficiaryService {

        private static final Logger log = LoggerFactory.getLogger(
                        BeneficiaryServiceImpl.class);

        private final BeneficiaryRepository beneficiaryRepository;

        private final AccountRepository accountRepository;

        private final CurrentUserService currentUserService;

        // Constructor injection

        public BeneficiaryServiceImpl(
                        BeneficiaryRepository beneficiaryRepository,
                        AccountRepository accountRepository,
                        CurrentUserService currentUserService) {

                this.beneficiaryRepository = beneficiaryRepository;
                this.accountRepository = accountRepository;
                this.currentUserService = currentUserService;
        }

        // 1. ADD BENEFICIARY

        @Override
        public BeneficiaryResponse addBeneficiary(
                        BeneficiaryRequest request) {

                Customer customer = getAuthenticatedCustomer();

                String accountNumber = request.accountNumber();

                // Validate bank name

                if (!"Mitra Bank".equalsIgnoreCase(
                                request.bankName().trim())) {

                        throw new BusinessException(
                                        "Only Mitra Bank beneficiaries are supported",
                                        HttpStatus.BAD_REQUEST);
                }

                // Validate destination account

                validateDestinationAccount(
                                accountNumber,
                                customer.getCustomerId());

                // Check duplicate beneficiary

                boolean exists = beneficiaryRepository
                                .existsByCustomer_CustomerIdAndAccountNumber(
                                                customer.getCustomerId(),
                                                accountNumber);

                if (exists) {

                        throw new BusinessException(
                                        "Beneficiary already exists. Reactivate it if inactive.",
                                        HttpStatus.CONFLICT);
                }

                // Create entity

                Beneficiary beneficiary = new Beneficiary();

                beneficiary.setCustomer(customer);

                beneficiary.setBeneficiaryName(
                                request.beneficiaryName().trim());

                beneficiary.setAccountNumber(accountNumber);

                beneficiary.setBankName("Mitra Bank");

                beneficiary.setStatus("ACTIVE");

                Beneficiary savedBeneficiary;

                try {

                        savedBeneficiary = beneficiaryRepository.saveAndFlush(
                                        beneficiary);

                } catch (DataIntegrityViolationException ex) {

                        if (isDuplicateBeneficiary(ex)) {

                                throw new BusinessException(
                                                "Beneficiary already exists",
                                                HttpStatus.CONFLICT);
                        }

                        throw ex;
                }

                log.info(
                                "Beneficiary creation flushed: customerId={}, beneficiaryId={}",
                                customer.getCustomerId(),
                                savedBeneficiary.getBeneficiaryId());

                return mapToResponse(savedBeneficiary);
        }

        // 2. GET BENEFICIARY BY ID

        @Override
        @Transactional(readOnly = true)
        public BeneficiaryResponse getBeneficiaryById(
                        Long beneficiaryId) {

                Customer customer = getAuthenticatedCustomer();

                Beneficiary beneficiary = findOwnedBeneficiary(
                                beneficiaryId,
                                customer);

                return mapToResponse(beneficiary);
        }

        // 3. GET ALL BENEFICIARIES

        @Override
        @Transactional(readOnly = true)
        public List<BeneficiaryResponse> getAllBeneficiaries() {

                Customer customer = getAuthenticatedCustomer();

                return beneficiaryRepository
                                .findByCustomer_CustomerIdOrderByBeneficiaryIdDesc(
                                                customer.getCustomerId())
                                .stream()
                                .map(this::mapToResponse)
                                .toList();
        }

        // 4. UPDATE BENEFICIARY NAME

        @Override
        public BeneficiaryResponse updateBeneficiary(
                        Long beneficiaryId,
                        BeneficiaryUpdateRequest request) {

                Customer customer = getAuthenticatedCustomer();

                Beneficiary beneficiary = findOwnedBeneficiary(
                                beneficiaryId,
                                customer);

                if (!"ACTIVE".equals(beneficiary.getStatus())) {

                        throw new BusinessException(
                                        "Only active beneficiaries can be updated",
                                        HttpStatus.CONFLICT);
                }

                beneficiary.setBeneficiaryName(
                                request.beneficiaryName().trim());

                Beneficiary updatedBeneficiary = beneficiaryRepository.saveAndFlush(
                                beneficiary);

                log.info(
                                "Beneficiary name update flushed: beneficiaryId={}, customerId={}",
                                beneficiaryId,
                                customer.getCustomerId());

                return mapToResponse(updatedBeneficiary);
        }

        // 5. UPDATE BENEFICIARY STATUS

        @Override
        public BeneficiaryResponse updateBeneficiaryStatus(
                        Long beneficiaryId,
                        BeneficiaryStatusRequest request) {

                Customer customer = getAuthenticatedCustomer();

                Beneficiary beneficiary = findOwnedBeneficiary(
                                beneficiaryId,
                                customer);

                String currentStatus = beneficiary.getStatus();

                String newStatus = request.status();

                if (!"ACTIVE".equals(newStatus)
                                && !"INACTIVE".equals(newStatus)) {

                        throw new BusinessException(
                                        "Invalid beneficiary status",
                                        HttpStatus.BAD_REQUEST);
                }

                if ("BLOCKED".equals(currentStatus)) {

                        throw new BusinessException(
                                        "Blocked beneficiary cannot be modified",
                                        HttpStatus.CONFLICT);
                }

                // Validate destination before activation

                if ("ACTIVE".equals(newStatus)) {

                        validateDestinationAccount(
                                        beneficiary.getAccountNumber(),
                                        customer.getCustomerId());
                }

                // Avoid unnecessary update

                if (newStatus.equals(currentStatus)) {

                        return mapToResponse(beneficiary);
                }

                beneficiary.setStatus(newStatus);

                Beneficiary updatedBeneficiary = beneficiaryRepository.saveAndFlush(
                                beneficiary);

                log.info(
                                "Beneficiary status update flushed: beneficiaryId={}, oldStatus={}, newStatus={}",
                                beneficiaryId,
                                currentStatus,
                                newStatus);

                return mapToResponse(updatedBeneficiary);
        }

        // 6. SOFT DELETE BENEFICIARY

        @Override
        public void deleteBeneficiary(Long beneficiaryId) {

                Customer customer = getAuthenticatedCustomer();

                Beneficiary beneficiary = findOwnedBeneficiary(
                                beneficiaryId,
                                customer);

                if ("BLOCKED".equals(beneficiary.getStatus())) {

                        throw new BusinessException(
                                        "Blocked beneficiary cannot be deleted",
                                        HttpStatus.CONFLICT);
                }

                if ("INACTIVE".equals(beneficiary.getStatus())) {

                        return;
                }

                beneficiary.setStatus("INACTIVE");

                beneficiaryRepository.saveAndFlush(beneficiary);

                log.info(
                                "Beneficiary deactivation flushed: beneficiaryId={}, customerId={}",
                                beneficiaryId,
                                customer.getCustomerId());
        }

        // 7. GET AUTHENTICATED CUSTOMER

        private Customer getAuthenticatedCustomer() {

                Customer customer = currentUserService.getCurrentCustomer();

                if (!"CUSTOMER".equals(customer.getRole())) {

                        throw new BusinessException(
                                        "Customer access required",
                                        HttpStatus.FORBIDDEN);
                }

                return customer;
        }

        // 8. VALIDATE BENEFICIARY OWNERSHIP

        private Beneficiary findOwnedBeneficiary(
                        Long beneficiaryId,
                        Customer customer) {

                Beneficiary beneficiary = beneficiaryRepository
                                .findById(beneficiaryId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Beneficiary not found"));

                Long ownerId = beneficiary.getCustomer().getCustomerId();

                if (!ownerId.equals(customer.getCustomerId())) {

                        throw new BusinessException(
                                        "You are not authorized to access this beneficiary",
                                        HttpStatus.FORBIDDEN);
                }

                return beneficiary;
        }

        // 9. VALIDATE DESTINATION ACCOUNT

        private void validateDestinationAccount(
                        String accountNumber,
                        Long customerId) {

                Account destinationAccount = accountRepository
                                .findByAccountNumber(accountNumber)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Destination account not found"));

                // Prevent adding own account

                if (destinationAccount.getCustomer()
                                .getCustomerId().equals(customerId)) {

                        throw new BusinessException(
                                        "You cannot add your own account as a beneficiary",
                                        HttpStatus.BAD_REQUEST);
                }

                // Validate account status

                if (!"ACTIVE".equals(
                                destinationAccount.getStatus())) {

                        throw new BusinessException(
                                        "Destination account is not active",
                                        HttpStatus.CONFLICT);
                }

                // Validate receiver customer status

                if (!"ACTIVE".equals(
                                destinationAccount.getCustomer().getStatus())) {

                        throw new BusinessException(
                                        "Destination customer is not active",
                                        HttpStatus.CONFLICT);
                }
        }

        // 10. HANDLE DUPLICATE DATABASE CONSTRAINT

        private boolean isDuplicateBeneficiary(Throwable ex) {

                Throwable cause = ex;

                while (cause != null) {

                        if (cause instanceof org.hibernate.exception.ConstraintViolationException violation) {

                                return "uq_beneficiary_customer_account"
                                                .equals(violation.getConstraintName());
                        }

                        cause = cause.getCause();
                }

                return false;
        }

        // 11. CONVERT ENTITY TO RESPONSE DTO

        private BeneficiaryResponse mapToResponse(
                        Beneficiary beneficiary) {

                return new BeneficiaryResponse(

                                beneficiary.getBeneficiaryId(),

                                beneficiary.getCustomer().getCustomerId(),

                                beneficiary.getBeneficiaryName(),

                                beneficiary.getAccountNumber(),

                                beneficiary.getBankName(),

                                beneficiary.getStatus(),

                                beneficiary.getCreatedAt());
        }
}
