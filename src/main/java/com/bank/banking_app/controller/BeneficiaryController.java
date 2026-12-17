package com.bank.banking_app.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.bank.banking_app.dto.BeneficiaryRequest;
import com.bank.banking_app.dto.BeneficiaryResponse;
import com.bank.banking_app.dto.BeneficiaryStatusRequest;
import com.bank.banking_app.dto.BeneficiaryUpdateRequest;
import com.bank.banking_app.service.BeneficiaryService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/beneficiaries")
public class BeneficiaryController {

    private final BeneficiaryService beneficiaryService;

    public BeneficiaryController(
            BeneficiaryService beneficiaryService) {

        this.beneficiaryService = beneficiaryService;
    }

    // 1. Add beneficiary

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BeneficiaryResponse addBeneficiary(
            @Valid @RequestBody BeneficiaryRequest request) {

        return beneficiaryService.addBeneficiary(request);
    }

    // 2. Get beneficiary by ID

    @GetMapping("/{beneficiaryId}")
    public BeneficiaryResponse getBeneficiaryById(
            @PathVariable Long beneficiaryId) {

        return beneficiaryService
                .getBeneficiaryById(beneficiaryId);
    }

    // 3. Get all beneficiaries

    @GetMapping
    public List<BeneficiaryResponse> getAllBeneficiaries() {

        return beneficiaryService.getAllBeneficiaries();
    }

    // 4. Update beneficiary name

    @PutMapping("/{beneficiaryId}")
    public BeneficiaryResponse updateBeneficiary(
            @PathVariable Long beneficiaryId,
            @Valid @RequestBody
            BeneficiaryUpdateRequest request) {

        return beneficiaryService.updateBeneficiary(
                beneficiaryId,
                request
        );
    }

    // 5. Update beneficiary status

    @PatchMapping("/{beneficiaryId}/status")
    public BeneficiaryResponse updateBeneficiaryStatus(
            @PathVariable Long beneficiaryId,
            @Valid @RequestBody
            BeneficiaryStatusRequest request) {

        return beneficiaryService.updateBeneficiaryStatus(
                beneficiaryId,
                request
        );
    }

    // 6. Delete beneficiary

    @DeleteMapping("/{beneficiaryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBeneficiary(
            @PathVariable Long beneficiaryId) {

        beneficiaryService.deleteBeneficiary(
                beneficiaryId
        );
    }
}

// Annotation	Purpose
// @RestController	    Returns REST API response
// @RequestMapping	    Defines common endpoint
// @PostMapping	    Creates a resource
// @GetMapping	    Retrieves resource
// @PutMapping	    Updates beneficiary's editable details
// @PatchMapping	    Performs partial update
// @DeleteMapping	    Deletes or deactivates resource
// @RequestBody	    Converts incoming JSON into Java object
// @PathVariable	Retrieves ID from URL
// @Valid	        Executes DTO validation
// @ResponseStatus	Defines HTTP response status
