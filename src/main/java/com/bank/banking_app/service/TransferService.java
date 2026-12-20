
package com.bank.banking_app.service;

import com.bank.banking_app.dto.TransferOptionsResponse;
import com.bank.banking_app.dto.TransferRequest;
import com.bank.banking_app.dto.TransferResponse;

public interface TransferService {

    TransferOptionsResponse getTransferOptions();

    TransferResponse transferMoney(TransferRequest request);
}
