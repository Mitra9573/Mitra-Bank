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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * HTTPS provider adapters. No secrets or recipient information in application
 * logs.
 */
@Component
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
public class NotificationGateway {
    public record Result(String status, String code, String providerId) {
    }

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json;
    private final boolean emailEnabled, smsEnabled;
    private final String mode, brevoKey, brevoFrom, sid, token, from, service;

    public NotificationGateway(ObjectMapper json,
            @Value("${app.notifications.mode:mock}") String mode,
            @Value("${app.notifications.email-enabled:true}") boolean emailEnabled,
            @Value("${app.notifications.sms-enabled:true}") boolean smsEnabled,
            @Value("${app.notifications.brevo-key:}") String brevoKey,
            @Value("${app.notifications.brevo-from:}") String brevoFrom,
            @Value("${app.notifications.twilio-sid:}") String sid,
            @Value("${app.notifications.twilio-token:}") String token,
            @Value("${app.notifications.twilio-from:}") String from,
            @Value("${app.notifications.twilio-service:}") String service) {
        this.json = json;
        this.mode = mode;
        this.emailEnabled = emailEnabled;
        this.smsEnabled = smsEnabled;
        this.brevoKey = brevoKey;
        this.brevoFrom = brevoFrom;
        this.sid = sid;
        this.token = token;
        this.from = from;
        this.service = service;
        if (!mode.equals("mock") && !mode.equals("real"))
            throw new IllegalArgumentException("Notification mode must be mock or real");
        if (mode.equals("real") && emailEnabled && (brevoKey.isBlank() || brevoFrom.isBlank()))
            throw new IllegalArgumentException("Configure Brevo API key and verified sender");
        if (mode.equals("real") && smsEnabled &&
                (!sid.matches("AC[0-9a-fA-F]{32}") || token.isBlank()
                        || (from.isBlank() && service.isBlank())))
            throw new IllegalArgumentException("Configure Twilio account and approved sender");
    }

    public Result send(String captureMode, String channel, String destination, String subject, String message) {
        if (!mode.equals(captureMode))
            return new Result("SKIPPED", "MODE_CHANGED", null);
        if ((channel.equals("EMAIL") && !emailEnabled) || (channel.equals("SMS") && !smsEnabled))
            return new Result("SKIPPED", "CHANNEL_DISABLED", null);
        if (mode.equals("mock"))
            return new Result("MOCK_SENT", "MOCK", null);
        try {
            HttpRequest req;
            if (channel.equals("EMAIL")) {
                String body = json.writeValueAsString(Map.of(
                        "sender", Map.of("name", "Mitra Bank", "email", brevoFrom),
                        "to", List.of(Map.of("email", destination)),
                        "subject", subject, "textContent", message));
                req = HttpRequest.newBuilder(URI.create("https://api.brevo.com/v3/smtp/email"))
                        .timeout(Duration.ofSeconds(15))
                        .header("api-key", brevoKey).header("Content-Type", "application/json")
                        .header("Accept", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            } else if (channel.equals("SMS")) {
                String body = "To=" + enc(destination) + "&Body=" + enc(message)
                        + (service.isBlank() ? "&From=" + enc(from) : "&MessagingServiceSid=" + enc(service));
                String auth = Base64.getEncoder().encodeToString((sid + ":" + token)
                        .getBytes(StandardCharsets.UTF_8));
                req = HttpRequest.newBuilder(URI.create(
                        "https://api.twilio.com/2010-04-01/Accounts/" + sid + "/Messages.json"))
                        .timeout(Duration.ofSeconds(15)).header("Authorization", "Basic " + auth)
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            } else {
                return new Result("FAILED", "UNSUPPORTED_CHANNEL", null);
            }
            HttpResponse<String> response = http.send(req, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                String providerId = json.readTree(response.body())
                        .path(channel.equals("EMAIL") ? "messageId" : "sid").asText("");
                if (providerId.isBlank() || providerId.length() > 255)
                    return new Result("UNKNOWN", "MISSING_PROVIDER_ID", null);
                return new Result("ACCEPTED", "HTTP_" + status, providerId);
            }
            if (status == 429)
                return new Result("PENDING", "RATE_LIMITED", null);
            // Ambiguous server errors are not blindly retried: acceptance may have
            // occurred.
            if (status >= 500 || status == 408)
                return new Result("UNKNOWN", "HTTP_" + status, null);
            return new Result("FAILED", "HTTP_" + status, null);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new Result("UNKNOWN", "INTERRUPTED", null);
        } catch (Exception ex) {
            return new Result("UNKNOWN", "UNCONFIRMED", null);
        }
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
