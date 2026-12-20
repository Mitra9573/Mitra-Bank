package com.bank.banking_app.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import com.bank.banking_app.dto.TransferRequest;
import com.bank.banking_app.dto.TransferResponse;
import com.bank.banking_app.service.IdempotencyService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private static final Logger log = LoggerFactory.getLogger(PaymentController.class);

    private final IdempotencyService idempotencyService;

    public PaymentController(IdempotencyService idempotencyService) {
        this.idempotencyService = idempotencyService;
    }

    @PostMapping("/transfer")
    @ResponseStatus(HttpStatus.CREATED)
    public TransferResponse transferFunds(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {

        // Never log the JWT, idempotency key or financial details.
        log.debug("Transfer request reached PaymentController");
        System.out.println("PaymentController reached");
        return idempotencyService.processTransfer(idempotencyKey, request);
    }
}
