package com.bank.banking_app.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetMailService {
    private final JavaMailSender sender;
    private final String from;

    public PasswordResetMailService(JavaMailSender sender,
            @Value("${app.password-reset.from}") String from) {
        this.sender = sender;
        this.from = from;
    }

    public void sendOtp(PasswordResetStore.OtpDelivery delivery) {
        send(delivery.email(), "Mitra Bank - Password reset OTP",
                "Your Mitra Bank password reset code is: " + delivery.otp()
                        + "\n\nThe code expires in five minutes and can be used only once."
                        + "\nNever share your code. If you did not request this, ignore this email.");
    }

    public void sendPasswordChanged(String email) {
        send(email, "Mitra Bank - Password changed",
                "Your password has been changed. Please log in again. "
                        + "If you did not make this change, contact your trusted support channel.");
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
