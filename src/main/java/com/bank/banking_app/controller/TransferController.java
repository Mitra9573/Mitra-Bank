
package com.bank.banking_app.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bank.banking_app.dto.TransferOptionsResponse;
import com.bank.banking_app.dto.TransferRequest;
import com.bank.banking_app.dto.TransferResponse;
import com.bank.banking_app.service.TransferService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(
            TransferService transferService) {

        this.transferService = transferService;
    }

    @GetMapping("/options")
    public TransferOptionsResponse getTransferOptions() {

        return transferService.getTransferOptions();
    }

    @PostMapping
    @org.springframework.web.bind.annotation.ResponseStatus(
            HttpStatus.OK)
    public TransferResponse transferMoney(
            @Valid @RequestBody TransferRequest request) {

        return transferService.transferMoney(request);
    }
}
