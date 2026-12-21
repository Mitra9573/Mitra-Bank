package com.bank.banking_app.controller;

import org.springframework.web.bind.annotation.*;
import com.bank.banking_app.dto.TransferOptionsResponse;
import com.bank.banking_app.service.TransferService;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @GetMapping("/options")
    public TransferOptionsResponse getTransferOptions() {
        return transferService.getTransferOptions();
    }
}
