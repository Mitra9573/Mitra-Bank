package com.bank.banking_app.service;

import java.util.List;

import com.bank.banking_app.dto.BeneficiaryRequest;
import com.bank.banking_app.dto.BeneficiaryResponse;
import com.bank.banking_app.dto.BeneficiaryStatusRequest;
import com.bank.banking_app.dto.BeneficiaryUpdateRequest;

public interface BeneficiaryService {

        BeneficiaryResponse addBeneficiary(
                        BeneficiaryRequest request);

        BeneficiaryResponse getBeneficiaryById(
                        Long beneficiaryId);

        List<BeneficiaryResponse> getAllBeneficiaries();

        BeneficiaryResponse updateBeneficiary(
                        Long beneficiaryId,
                        BeneficiaryUpdateRequest request);

        BeneficiaryResponse updateBeneficiaryStatus(
                        Long beneficiaryId,
                        BeneficiaryStatusRequest request);

        void deleteBeneficiary(
                        Long beneficiaryId);
}

// Method Business functionality
// addBeneficiary() Register new beneficiary
// getBeneficiaryById() Retrieve one beneficiary
// getAllBeneficiaries() Retrieve logged-in customer's beneficiaries
// updateBeneficiary() Update beneficiary name
// updateBeneficiaryStatus() Activate or deactivate beneficiary
// deleteBeneficiary() Perform soft deletion
