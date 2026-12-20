
package com.bank.banking_app.dto;

import java.math.BigDecimal;
import java.util.List;

public record TransferOptionsResponse(
    List<AccountOption> accounts,
    List<BeneficiaryOption> beneficiaries
) {

    public record AccountOption(
        Long accountId,
        String accountNumber,
        String accountType,
        BigDecimal balance
    ) {}

    public record BeneficiaryOption(
        Long beneficiaryId,
        String beneficiaryName,
        String accountNumber,
        String bankName
    ) {}
}
