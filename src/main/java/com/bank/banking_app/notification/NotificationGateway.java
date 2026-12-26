package com.bank.banking_app.notification;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

/**
 * HTTPS provider adapters.
 * No secrets, OTP values or recipient information in application logs.
 */
@Component
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
public class NotificationGateway {

        private static final Logger log = LoggerFactory.getLogger(NotificationGateway.class);

        public record Result(
                        String status,
                        String code,
                        String providerId) {
        }

        private final HttpClient http = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .build();

        private final ObjectMapper json;

        private final boolean emailEnabled;
        private final boolean smsEnabled;

        private final String mode;
        private final String emailProvider;
        private final GmailEmailGateway gmail;
        private final String brevoKey;
        private final String brevoFrom;
        private final String sid;
        private final String token;
        private final String from;
        private final String service;

        // Keep the original constructor available for existing direct callers/tests.
        public NotificationGateway(ObjectMapper json, String mode,
                        boolean emailEnabled, boolean smsEnabled, String brevoKey,
                        String brevoFrom, String sid, String token, String from, String service) {
                this(json, mode, emailEnabled, smsEnabled, brevoKey, brevoFrom,
                                sid, token, from, service, "brevo", "", "", "", "");
        }

        @Autowired
        public NotificationGateway(
                        ObjectMapper json,
                        @Value("${app.notifications.mode:mock}") String mode,
                        @Value("${app.notifications.email-enabled:true}") boolean emailEnabled,
                        @Value("${app.notifications.sms-enabled:true}") boolean smsEnabled,
                        @Value("${app.notifications.brevo-key:}") String brevoKey,
                        @Value("${app.notifications.brevo-from:}") String brevoFrom,
                        @Value("${app.notifications.twilio-sid:}") String sid,
                        @Value("${app.notifications.twilio-token:}") String token,
                        @Value("${app.notifications.twilio-from:}") String from,
                        @Value("${app.notifications.twilio-service:}") String service,
                        @Value("${app.notifications.email-provider:brevo}") String emailProvider,
                        @Value("${app.notifications.gmail-client-id:}") String gmailClientId,
                        @Value("${app.notifications.gmail-client-secret:}") String gmailClientSecret,
                        @Value("${app.notifications.gmail-refresh-token:}") String gmailRefreshToken,
                        @Value("${app.notifications.gmail-from:}") String gmailFrom) {

                this.json = json;
                this.mode = mode;
                this.emailProvider = emailProvider.trim().toLowerCase(java.util.Locale.ROOT);
                this.emailEnabled = emailEnabled;
                this.smsEnabled = smsEnabled;
                this.brevoKey = brevoKey;
                this.brevoFrom = brevoFrom;
                this.sid = sid;
                this.token = token;
                this.from = from;
                this.service = service;

                log.info(
                                "NotificationGateway initialized: mode={}, emailProvider={}, emailEnabled={}, smsEnabled={}",
                                mode,
                                this.emailProvider,
                                emailEnabled,
                                smsEnabled);

                // Validate notification mode
                if (!mode.equals("mock") && !mode.equals("real")) {

                        log.error("Invalid notification mode configured");

                        throw new IllegalArgumentException(
                                        "Notification mode must be mock or real");
                }

                if (!"brevo".equals(this.emailProvider) && !"gmail".equals(this.emailProvider)) {
                        throw new IllegalArgumentException("Email provider must be brevo or gmail");
                }

                this.gmail = "real".equals(mode) && emailEnabled && "gmail".equals(this.emailProvider)
                                ? new GmailEmailGateway(http, json, gmailClientId, gmailClientSecret,
                                                gmailRefreshToken, gmailFrom)
                                : null;

                // Validate Brevo configuration only when Brevo is selected.
                if (mode.equals("real") && emailEnabled && "brevo".equals(this.emailProvider) &&
                                (brevoKey.isBlank() || brevoFrom.isBlank())) {

                        log.error(
                                        "Brevo configuration missing: apiKeyConfigured={}, senderConfigured={}",
                                        !brevoKey.isBlank(),
                                        !brevoFrom.isBlank());

                        throw new IllegalArgumentException(
                                        "Configure Brevo API key and verified sender");
                }

                // Validate Twilio configuration
                if (mode.equals("real") && smsEnabled &&
                                (!sid.matches("AC[0-9a-fA-F]{32}") ||
                                                token.isBlank() ||
                                                (from.isBlank() && service.isBlank()))) {

                        log.error(
                                        "Twilio configuration invalid: sidValid={}, tokenConfigured={}, senderConfigured={}, serviceConfigured={}",
                                        sid.matches("AC[0-9a-fA-F]{32}"),
                                        !token.isBlank(),
                                        !from.isBlank(),
                                        !service.isBlank());

                        throw new IllegalArgumentException(
                                        "Configure Twilio account and approved sender");
                }

                log.info(
                                "NotificationGateway configuration validated successfully");
        }

        public Result send(
                        String captureMode,
                        String channel,
                        String destination,
                        String subject,
                        String message) {
                return send(captureMode, channel, destination, subject, message, null);
        }

        // Optional HTML for email only. Existing OTP and SMS callers remain unchanged.
        public Result send(
                        String captureMode,
                        String channel,
                        String destination,
                        String subject,
                        String message,
                        String html) {

                long startTime = System.nanoTime();

                String provider = "EMAIL".equals(channel)
                                ? ("gmail".equals(emailProvider) ? "GMAIL" : "BREVO")
                                : "SMS".equals(channel)
                                                ? "TWILIO"
                                                : "UNSUPPORTED";

                log.info(
                                "Notification request started: provider={}, mode={}",
                                provider,
                                mode);

                // Check notification mode
                if (!mode.equals(captureMode)) {

                        log.warn(
                                        "Notification skipped: reason=MODE_CHANGED, provider={}",
                                        provider);

                        return new Result(
                                        "SKIPPED",
                                        "MODE_CHANGED",
                                        null);
                }

                // Check supported channel
                if (!"EMAIL".equals(channel) &&
                                !"SMS".equals(channel)) {

                        log.warn(
                                        "Notification failed: reason=UNSUPPORTED_CHANNEL");

                        return new Result(
                                        "FAILED",
                                        "UNSUPPORTED_CHANNEL",
                                        null);
                }

                // Check whether channel is enabled
                if (("EMAIL".equals(channel) && !emailEnabled) ||
                                ("SMS".equals(channel) && !smsEnabled)) {

                        log.warn(
                                        "Notification skipped: provider={}, reason=CHANNEL_DISABLED",
                                        provider);

                        return new Result(
                                        "SKIPPED",
                                        "CHANNEL_DISABLED",
                                        null);
                }

                // Mock mode
                if (mode.equals("mock")) {

                        log.info(
                                        "Mock notification sent successfully: provider={}",
                                        provider);

                        return new Result(
                                        "MOCK_SENT",
                                        "MOCK",
                                        null);
                }

                // The same gateway is used by registration OTP and transaction notifications.
                if ("EMAIL".equals(channel) && "gmail".equals(emailProvider)) {
                        return gmail.send(destination, subject, message, html);
                }

                // NEW: Track failing operation and HTTP response status
                String stage = "BUILD_REQUEST";
                Integer responseStatus = null;

                try {

                        HttpRequest req;

                        // Brevo Email Provider
                        if ("EMAIL".equals(channel)) {

                                log.debug("Preparing Brevo email request");

                                Map<String, Object> payload = new java.util.LinkedHashMap<>(
                                                Map.of(
                                                                "sender", Map.of(
                                                                                "name", "Mitra Bank",
                                                                                "email", brevoFrom),
                                                                "to", List.of(
                                                                                Map.of("email", destination)),
                                                                "subject", subject,
                                                                "textContent", message));
                                if (html != null) {
                                        payload.put("htmlContent", html);
                                }
                                String body = json.writeValueAsString(payload);

                                req = HttpRequest.newBuilder(
                                                URI.create(
                                                                "https://api.brevo.com/v3/smtp/email"))
                                                .timeout(Duration.ofSeconds(15))
                                                .header("api-key", brevoKey)
                                                .header("Content-Type", "application/json")
                                                .header("Accept", "application/json")
                                                .POST(
                                                                HttpRequest.BodyPublishers.ofString(body))
                                                .build();

                        } else {

                                // Twilio SMS Provider
                                log.debug("Preparing Twilio SMS request");

                                String body = "To=" + enc(destination) +
                                                "&Body=" + enc(message) +
                                                (service.isBlank()
                                                                ? "&From=" + enc(from)
                                                                : "&MessagingServiceSid=" + enc(service));

                                String auth = Base64.getEncoder()
                                                .encodeToString(
                                                                (sid + ":" + token)
                                                                                .getBytes(StandardCharsets.UTF_8));

                                req = HttpRequest.newBuilder(
                                                URI.create(
                                                                "https://api.twilio.com/2010-04-01/Accounts/"
                                                                                + sid +
                                                                                "/Messages.json"))
                                                .timeout(Duration.ofSeconds(15))
                                                .header("Authorization", "Basic " + auth)
                                                .header(
                                                                "Content-Type",
                                                                "application/x-www-form-urlencoded")
                                                .POST(
                                                                HttpRequest.BodyPublishers.ofString(body))
                                                .build();
                        }

                        // NEW: Track HTTP sending stage
                        stage = "SEND_HTTP";

                        log.info(
                                        "Sending notification HTTP request: provider={}",
                                        provider);

                        HttpResponse<String> response = http.send(
                                        req,
                                        HttpResponse.BodyHandlers.ofString());

                        // NEW: Capture HTTP response status
                        responseStatus = response.statusCode();

                        // NEW: Track response processing stage
                        stage = "PROCESS_RESPONSE";

                        int status = responseStatus;

                        long elapsedMs = (System.nanoTime() - startTime) / 1_000_000;

                        log.info(
                                        "Notification provider response: provider={}, httpStatus={}, elapsedMs={}",
                                        provider,
                                        status,
                                        elapsedMs);

                        // Successful provider response
                        if (status >= 200 && status < 300) {

                                String providerId = json.readTree(response.body())
                                                .path(
                                                                "EMAIL".equals(channel)
                                                                                ? "messageId"
                                                                                : "sid")
                                                .asText("");

                                if (providerId.isBlank() ||
                                                providerId.length() > 255) {

                                        log.warn(
                                                        "Notification acceptance unconfirmed: provider={}, httpStatus={}, reason=MISSING_PROVIDER_ID",
                                                        provider,
                                                        status);

                                        return new Result(
                                                        "UNKNOWN",
                                                        "MISSING_PROVIDER_ID",
                                                        null);
                                }

                                log.info(
                                                "Notification accepted successfully: provider={}, httpStatus={}",
                                                provider,
                                                status);

                                return new Result(
                                                "ACCEPTED",
                                                "HTTP_" + status,
                                                providerId);
                        }

                        // Rate limit
                        if (status == 429) {

                                log.warn(
                                                "Notification provider rate limited: provider={}, httpStatus={}",
                                                provider,
                                                status);

                                return new Result(
                                                "PENDING",
                                                "RATE_LIMITED",
                                                null);
                        }

                        // Server errors or request timeout
                        // Do not blindly retry ambiguous provider responses.
                        if (status >= 500 || status == 408) {

                                log.warn(
                                                "Notification delivery unconfirmed: provider={}, httpStatus={}",
                                                provider,
                                                status);

                                return new Result(
                                                "UNKNOWN",
                                                "HTTP_" + status,
                                                null);
                        }

                        // Other provider errors
                        log.error(
                                        "Notification provider rejected request: provider={}, httpStatus={}",
                                        provider,
                                        status);

                        return new Result(
                                        "FAILED",
                                        "HTTP_" + status,
                                        null);

                } catch (InterruptedException ex) {

                        Thread.currentThread().interrupt();

                        log.warn(
                                        "Notification request interrupted: provider={}, stage={}, httpStatus={}",
                                        provider,
                                        stage,
                                        responseStatus);

                        return new Result(
                                        "UNKNOWN",
                                        "INTERRUPTED",
                                        null);

                } catch (Exception ex) {

                        // NEW: Identify the underlying exception
                        Throwable rootCause = ex;

                        for (int i = 0; i < 10 && rootCause.getCause() != null; i++) {

                                if (rootCause.getCause() == rootCause) {
                                        break;
                                }

                                rootCause = rootCause.getCause();
                        }

                        // NEW: Safe diagnostic logging
                        log.error(
                                        "Notification gateway failed: stage={}, httpStatus={}, exception={}, rootCause={}",
                                        stage,
                                        responseStatus,
                                        ex.getClass().getName(),
                                        rootCause.getClass().getName());

                        return new Result(
                                        "UNKNOWN",
                                        "UNCONFIRMED",
                                        null);
                }
        }

        private static String enc(String value) {

                return URLEncoder.encode(
                                value,
                                StandardCharsets.UTF_8);
        }
}
