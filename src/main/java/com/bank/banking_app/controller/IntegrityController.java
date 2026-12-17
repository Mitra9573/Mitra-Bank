package com.bank.banking_app.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bank.banking_app.dto.IntegrityReportResponse;
import com.bank.banking_app.service.IntegrityService;

@RestController
@RequestMapping("/api/integrity")
public class IntegrityController {

    private final IntegrityService integrityService;

    public IntegrityController(
            IntegrityService integrityService) {

        this.integrityService = integrityService;
    }

    // ==========================================
    // GET FINANCIAL INTEGRITY REPORT
    // ==========================================

    @GetMapping("/report")
    public IntegrityReportResponse getIntegrityReport() {

        return integrityService.generateReport();
    }
}
