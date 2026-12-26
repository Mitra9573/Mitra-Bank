package com.bank.banking_app.notification;

import java.math.BigDecimal;
import java.net.URI;

final class TransactionNotificationContent {

    private TransactionNotificationContent() {
    }

    record Content(
            String subject,
            String text,
            String html) {
    }

    // Generate frontend login URL
    static String loginUrl(String frontendUrl) {

        URI origin = URI.create(frontendUrl.trim());

        String host = origin.getHost();
        String scheme = origin.getScheme();

        boolean local = host != null
                && ("localhost".equalsIgnoreCase(host)
                        || "127.0.0.1".equals(host));

        if (host == null
                || origin.getRawUserInfo() != null
                || origin.getRawQuery() != null
                || origin.getRawFragment() != null
                || !(origin.getRawPath().isEmpty()
                        || "/".equals(origin.getRawPath()))
                || !("https".equalsIgnoreCase(scheme)
                        || ("http".equalsIgnoreCase(scheme)
                                && local))) {

            throw new IllegalArgumentException(
                    "Invalid FRONTEND_URL configuration");
        }

        return origin.toASCIIString()
                .replaceFirst("/$", "") + "/login";
    }

    // Generate debit and credit notifications
    static Content build(
            String direction,
            BigDecimal amount,
            String reference,
            BigDecimal balanceAfter,
            String loginUrl) {

        if (!"DEBIT".equals(direction)
                && !"CREDIT".equals(direction)) {

            throw new IllegalArgumentException(
                    "Unsupported transaction direction");
        }

        boolean debit = "DEBIT".equals(direction);

        String title = debit
                ? "Debit Notification"
                : "Credit Notification";

        String action = debit
                ? "debited from"
                : "credited to";

        String color = debit
                ? "#b42318"
                : "#15803d";

        String amountText = "INR " + amount.toPlainString();

        String balanceText = balanceAfter == null
                ? "Check your balance in the account dashboard."
                : "Balance after transaction: INR "
                        + balanceAfter.toPlainString();

        String subject = "Mitra Bank - "
                + direction + " notification";

        String text = "Dear Customer,\n\n"
                + amountText + " has been "
                + action + " your account.\n\n"
                + balanceText + "\n\n"
                + "Transaction Reference: " + reference + "\n\n"
                + "Login to view: " + loginUrl + "\n\n"
                + "Never share your password or OTP.\n"
                + "Mitra Bank";

        String html = """
                <!DOCTYPE html>
                <html>
                <body style="font-family:Arial,sans-serif;
                             background:#f1f5f9;
                             padding:20px;">

                <div style="max-width:520px;margin:auto;
                            background:#ffffff;
                            border:1px solid #dbe4ee;
                            border-radius:12px;">

                    <div style="background:#12366a;
                                color:white;padding:20px;
                                font-size:24px;font-weight:bold;">
                        Mitra Bank
                    </div>

                    <div style="padding:24px;color:#172b4d;">

                        <h2>%s</h2>

                        <p>Dear Customer,</p>

                        <h1 style="color:%s;">%s</h1>

                        <p>Amount %s your account.</p>

                        <div style="background:#eef4fa;
                                    padding:16px;
                                    border-radius:8px;
                                    font-weight:bold;">
                            %s
                        </div>

                        <p>Transaction Reference: %s</p>

                        <p>
                            <a href="%s"
                               style="display:inline-block;
                                      background:#1949b8;
                                      color:white;
                                      padding:12px 24px;
                                      border-radius:6px;
                                      text-decoration:none;">
                                Login to view
                            </a>
                        </p>

                        <p style="font-size:13px;">
                            Never share your password or OTP.
                        </p>

                        <p>Regards,<br>Mitra Bank</p>

                    </div>
                </div>

                </body>
                </html>
                """.formatted(
                title,
                color,
                escape(amountText),
                action,
                escape(balanceText),
                escape(reference),
                escape(loginUrl));

        return new Content(subject, text, html);
    }

    private static String escape(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}