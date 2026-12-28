package com.bank.banking_app.notification;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FirebasePushGatewayDetailsTest {
    @Test
    void usesDebitAndCreditSnapshots() {
        var amount = new BigDecimal("2");
        assertEquals("\u20B92.00 debited. Balance after transfer: \u20B9474.00",
                FirebasePushGateway.bodyFor("TRANSFER_DEBIT", amount, new BigDecimal("474")));
        assertEquals("\u20B92.00 credited. Balance after transfer: \u20B9502.00",
                FirebasePushGateway.bodyFor("TRANSFER_CREDIT", amount, new BigDecimal("502")));
        assertEquals("Mitra Bank - Debit alert",
                FirebasePushGateway.titleFor("TRANSFER_DEBIT", amount, new BigDecimal("474")));
    }

    @Test
    void noSnapshotOrNoConsentMeansGenericNotification() {
        assertEquals("Incoming transfer received. Sign in to review.",
                FirebasePushGateway.bodyFor("TRANSFER_CREDIT", new BigDecimal("2"), null));
        assertEquals("Transfer successful. Sign in to review.",
                FirebasePushGateway.bodyFor("TRANSFER_DEBIT", null, null));
        assertEquals("Mitra Bank", FirebasePushGateway.titleFor("TRANSFER_DEBIT", null, null));
    }
}
