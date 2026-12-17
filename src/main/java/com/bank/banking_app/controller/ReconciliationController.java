package com.bank.banking_app.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.bank.banking_app.dto.ReconciliationBatchResponse;
import com.bank.banking_app.dto.ReconciliationItemResponse;
import com.bank.banking_app.dto.ReconciliationRequest;
import com.bank.banking_app.service.ReconciliationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/reconciliation")
public class ReconciliationController {

    private final ReconciliationService
        reconciliationService;

    public ReconciliationController(
            ReconciliationService reconciliationService) {

        this.reconciliationService =
            reconciliationService;
    }

    // Execute reconciliation
    @PostMapping("/run")
    @ResponseStatus(HttpStatus.CREATED)
    public ReconciliationBatchResponse runReconciliation(
            @Valid @RequestBody ReconciliationRequest request) {

        return reconciliationService
            .runReconciliation(request);
    }

    // Get all reconciliation batches
    @GetMapping("/batches")
    public List<ReconciliationBatchResponse>
            getAllBatches(

                @RequestParam(defaultValue = "0")
                int page,

                @RequestParam(defaultValue = "10")
                int size) {

        return reconciliationService
            .getAllBatches(page, size);
    }

    // Get reconciliation batch by ID
    @GetMapping("/batches/{batchId}")
    public ReconciliationBatchResponse getBatchById(
            @PathVariable Long batchId) {

        return reconciliationService
            .getBatchById(batchId);
    }

    // Get individual comparison results
    @GetMapping("/batches/{batchId}/items")
    public List<ReconciliationItemResponse>
            getBatchItems(

                @PathVariable Long batchId,

                @RequestParam(defaultValue = "0")
                int page,

                @RequestParam(defaultValue = "10")
                int size) {

        return reconciliationService
            .getBatchItems(batchId, page, size);
    }
}
