package com.bank.banking_app.notification;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.WebpushConfig;
import com.google.firebase.messaging.WebpushFcmOptions;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Lazy initialization: missing/unavailable credentials never prevent bank startup. */
@Service
public class FirebasePushGateway {
    private static final Logger log = LoggerFactory.getLogger(FirebasePushGateway.class);
    private final String projectId;
    private final String frontend;
    private FirebaseApp app;

    public FirebasePushGateway(@Value("${app.notifications.firebase-project-id:mitra-bank}") String projectId,
            @Value("${app.cors.allowed-origin:http://localhost:5173}") String frontend) {
        this.projectId = projectId;
        this.frontend = frontend;
    }

    private synchronized FirebaseMessaging messaging() throws IOException {
        if (app == null) {
            FirebaseOptions options = FirebaseOptions.builder()
                .setCredentials(GoogleCredentials.getApplicationDefault())
                .setProjectId(projectId).setConnectTimeout(5000).setReadTimeout(10000)
                .build();
            app = FirebaseApp.initializeApp(options, "mitra-push");
        }
        return FirebaseMessaging.getInstance(app);
    }

    public record Result(String status, String code, boolean unregistered) {}

    public Result send(String fid, String eventType) {
        return send(fid, eventType, null, null);
    }

    static String titleFor(String eventType, BigDecimal amount, BigDecimal balanceAfter) {
        if (amount != null && balanceAfter != null) {
            if ("TRANSFER_DEBIT".equals(eventType)) return "Mitra Bank - Debit alert";
            if ("TRANSFER_CREDIT".equals(eventType)) return "Mitra Bank - Credit alert";
        }
        return "Mitra Bank";
    }

    static String bodyFor(String eventType, BigDecimal amount, BigDecimal balanceAfter) {
        if (amount != null && balanceAfter != null) {
            if ("TRANSFER_DEBIT".equals(eventType))
                return money(amount) + " debited. Balance after transfer: " + money(balanceAfter);
            if ("TRANSFER_CREDIT".equals(eventType))
                return money(amount) + " credited. Balance after transfer: " + money(balanceAfter);
        }
        return switch (eventType) {
            case "ENROLLED" -> "Notifications are enabled on this browser.";
            case "TRANSFER_DEBIT" -> "Transfer successful. Sign in to review.";
            case "TRANSFER_CREDIT" -> "Incoming transfer received. Sign in to review.";
            case "TRANSFER_DECLINED" -> "Transfer declined. Sign in to review.";
            case "PASSWORD_CHANGED" -> "Password changed. Sign in to review account security.";
            default -> "An account update is available. Sign in to review.";
        };
    }

    private static String money(BigDecimal value) {
        return "\u20B9" + value.setScale(2).toPlainString();
    }

    public Result send(String fid, String eventType, BigDecimal amount, BigDecimal balanceAfter) {
        try {
            String body = bodyFor(eventType, amount, balanceAfter);
            String title = titleFor(eventType, amount, balanceAfter);
            WebpushConfig.Builder web = WebpushConfig.builder().putHeader("TTL", "300");
            // FCM links require HTTPS; local development uses the default origin.
            if (frontend.startsWith("https://") && !frontend.contains(","))
                web.setFcmOptions(WebpushFcmOptions.withLink(frontend.replaceAll("/+$", "") + "/login"));
            Message message = Message.builder().setFid(fid)
                    .setNotification(Notification.builder().setTitle(title)
                        .setBody(body).build())
                    .setWebpushConfig(web.build()).build();
            messaging().sendAsync(message).get(20, TimeUnit.SECONDS);
            log.info("Firebase push accepted: eventType={}", eventType);
            return new Result("ACCEPTED", "FCM_ACCEPTED", false);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new Result("UNKNOWN", "INTERRUPTED", false);
        } catch (Exception ex) {
            Throwable cause = ex instanceof java.util.concurrent.ExecutionException
                    && ex.getCause() != null ? ex.getCause() : ex;
            if (cause instanceof FirebaseMessagingException fcm) {
                String code = fcm.getMessagingErrorCode() == null ? "FCM_ERROR"
                        : fcm.getMessagingErrorCode().name();
                log.warn("Firebase push failed: code={}", code);
                if ("UNREGISTERED".equals(code)) return new Result("FAILED", code, true);
                if ("INVALID_ARGUMENT".equals(code) || "SENDER_ID_MISMATCH".equals(code)
                        || "THIRD_PARTY_AUTH_ERROR".equals(code))
                    return new Result("FAILED", code, false);
                return new Result("UNKNOWN", code, false);
            }
            log.warn("Firebase push outcome unavailable: {}", cause.getClass().getSimpleName());
            return new Result("UNKNOWN", "PROVIDER_UNAVAILABLE", false);
        }
    }

    @PreDestroy
    public synchronized void close() {
        if (app != null) {
            app.delete();
            app = null;
        }
    }
}
