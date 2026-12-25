package com.bank.banking_app.service;

import com.bank.banking_app.notification.NotificationGateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetMailService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetMailService.class);

    private final ObjectProvider<NotificationGateway> gatewayProvider;

    public PasswordResetMailService(
            ObjectProvider<NotificationGateway> gatewayProvider) {

        this.gatewayProvider = gatewayProvider;
    }

    public void sendOtp(PasswordResetStore.OtpDelivery delivery) {

        send(
                delivery.email(),
                "Mitra Bank - Password reset OTP",
                "Your Mitra Bank password reset code is: "
                        + delivery.otp()
                        + "\n\nThe code expires in five minutes."
                        + "\nNever share your OTP."
                        + "\nIf you did not request this, ignore this email.");
    }

    public void sendPasswordChanged(String email) {

        send(
                email,
                "Mitra Bank - Password changed",
                "Your password has been changed successfully."
                        + "\nIf you did not make this change,"
                        + " contact your trusted support channel.");
    }

    private void send(String to, String subject, String message) {

        NotificationGateway gateway = gatewayProvider.getIfAvailable();

        if (gateway == null) {
            throw new IllegalStateException(
                    "Notification gateway is unavailable");
        }

        NotificationGateway.Result result = gateway.send(
                "real",
                "EMAIL",
                to,
                subject,
                message);

        log.info(
                "Password reset email provider: status={}, code={}",
                result.status(),
                result.code());

        if (!"ACCEPTED".equals(result.status())) {
            throw new IllegalStateException(
                    "Password reset email delivery not confirmed");
        }
    }
}