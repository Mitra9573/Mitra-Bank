package com.bank.banking_app.service;

import com.bank.banking_app.dto.TransferRequest;
import com.bank.banking_app.dto.TransferResponse;

public interface PaymentService {

    TransferResponse transferFunds(TransferRequest request);

}
