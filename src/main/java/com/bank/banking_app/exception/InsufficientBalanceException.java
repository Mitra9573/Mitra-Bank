package com.bank.banking_app.exception;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.http.HttpStatus;

public class InsufficientBalanceException extends BusinessException {
    public InsufficientBalanceException(BigDecimal available, BigDecimal requested) {
        super("Insufficient account balance", HttpStatus.CONFLICT,
                "INSUFFICIENT_BALANCE", Map.of(),
                Map.of("availableBalance", available, "requestedAmount", requested));
    }
}
