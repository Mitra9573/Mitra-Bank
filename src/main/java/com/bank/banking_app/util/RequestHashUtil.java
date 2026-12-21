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

    public static String generateHash(TransferRequest request) {
        String reason = request.reason() == null ? "" : request.reason().trim();
        // Include reason; the old hash omitted it. Existing completed keys remain
        // reserved and may conflict after upgrade rather than executing again.
        String data = "FUND_TRANSFER_V2|" + request.fromAccountId() + "|"
                + request.beneficiaryId() + "|"
                + request.amount().setScale(2, RoundingMode.UNNECESSARY).toPlainString()
                + "|" + reason.length() + ":" + reason;
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(data.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Unable to generate request hash", ex);
        }
    }
}
