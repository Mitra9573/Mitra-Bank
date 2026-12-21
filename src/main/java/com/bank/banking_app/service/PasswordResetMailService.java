package com.bank.banking_app.service;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetMailService {
    private final JavaMailSender sender;
    private final String from;
    private final String origin;

    public PasswordResetMailService(JavaMailSender sender,
            @Value("${app.password-reset.from}") String from,
            @Value("${app.password-reset.frontend-origin}") String origin) {
        this.sender = sender;
        this.from = from;
        URI uri = URI.create(origin);
        boolean localHttp = "http".equalsIgnoreCase(uri.getScheme())
                && ("localhost".equalsIgnoreCase(uri.getHost()) || "127.0.0.1".equals(uri.getHost()));
        if (uri.getHost() == null || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null || uri.getRawFragment() != null
                || !(uri.getPath().isEmpty() || "/".equals(uri.getPath()))
                || (!"https".equalsIgnoreCase(uri.getScheme()) && !localHttp)) {
            throw new IllegalArgumentException("Configure an HTTPS frontend origin or local HTTP");
        }
        this.origin = origin.endsWith("/") ? origin.substring(0, origin.length() - 1) : origin;
    }

    public void sendResetLink(PasswordResetStore.ResetDelivery delivery) {
        String link = origin + "/reset-password#token=" + delivery.token();
        send(delivery.email(), "Mitra Bank - Password reset request",
                "We received a request to reset your Mitra Bank password.\n\n"
                        + "Open this link to choose a new password:\n" + link
                        + "\n\nThis link expires after 15 minutes and works only once."
                        + "\nIf you did not request a reset, ignore this email."
                        + "\nNever share the reset link with anyone.\n\nMitra Bank");
    }

    public void sendPasswordChanged(String email) {
        // Do not promise JWT/session invalidation until that implementation is
        // verified.
        send(email, "Mitra Bank - Password changed",
                "Your Mitra Bank password has been changed.\n"
                        + "If you did not make this change, contact the bank using your trusted support channel.");
    }

    private void send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        sender.send(message);
    }
}
