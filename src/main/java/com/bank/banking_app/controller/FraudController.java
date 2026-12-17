package com.bank.banking_app.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.bank.banking_app.dto.FraudAlertResponse;
import com.bank.banking_app.dto.FraudScanResponse;
import com.bank.banking_app.service.FraudService;

@RestController
@RequestMapping("/api/fraud")
public class FraudController {

    private final FraudService fraudService;

    public FraudController(
            FraudService fraudService) {

        this.fraudService = fraudService;
    }

    @PostMapping("/scan")
    public FraudScanResponse scan() {

        return fraudService.scan();
    }

    @GetMapping("/alerts")
    public List<FraudAlertResponse> getAlerts(

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "10")
            int size) {

        return fraudService.getAlerts(
            page,
            size
        );
    }

    @PatchMapping("/alerts/{alertId}/review")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reviewAlert(
            @PathVariable Long alertId) {

        fraudService.reviewAlert(alertId);
    }
}
