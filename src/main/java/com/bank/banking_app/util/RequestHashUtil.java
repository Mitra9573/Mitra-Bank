package com.bank.banking_app.util;

import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import com.bank.banking_app.dto.TransferRequest;

public final class RequestHashUtil {

    private RequestHashUtil() {
    }

    public static String generateHash(
            TransferRequest request) {

        String data =
                "FUND_TRANSFER|"
                + request.fromAccountId() + "|"
                + request.beneficiaryId() + "|"
                + request.amount()
                    .setScale(2, RoundingMode.UNNECESSARY)
                    .toPlainString();

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    data.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException ex) {

            throw new IllegalStateException(
                    "Unable to generate request hash", ex
            );
        }
    }
}
