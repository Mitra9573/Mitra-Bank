package com.bank.banking_app.notification;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.Properties;

import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.internet.MimeBodyPart;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.ObjectMapper;

/**
 * Gmail send-only HTTPS adapter. No SMTP connection or Gmail inbox access.
 * Owned by NotificationGateway; instantiated only for real Gmail delivery.
 */
public final class GmailEmailGateway {
    private static final Logger log = LoggerFactory.getLogger(GmailEmailGateway.class);
    private static final URI TOKEN_URI = URI.create("https://oauth2.googleapis.com/token");
    private static final URI SEND_URI = URI.create("https://gmail.googleapis.com/gmail/v1/users/me/messages/send");

    private final HttpClient http;
    private final ObjectMapper json;
    private final String clientId;
    private final String clientSecret;
    private final String refreshToken;
    private final String from;
    private final URI tokenUri;
    private final URI sendUri;

    // All cache access is synchronized. No credentials are written to logs or DB.
    private String cachedAccessToken;
    private Instant refreshAt = Instant.EPOCH;

    public GmailEmailGateway(HttpClient http, ObjectMapper json, String clientId,
            String clientSecret, String refreshToken, String from) {
        this(http, json, clientId, clientSecret, refreshToken, from, TOKEN_URI, SEND_URI);
    }

    // Package-private endpoint override, used only by local HTTP tests.
    GmailEmailGateway(HttpClient http, ObjectMapper json, String clientId,
            String clientSecret, String refreshToken, String from,
            URI tokenUri, URI sendUri) {
        this.http = http;
        this.json = json;
        this.clientId = required(clientId);
        this.clientSecret = required(clientSecret);
        this.refreshToken = required(refreshToken);
        this.from = required(from);
        this.tokenUri = tokenUri;
        this.sendUri = sendUri;
        try {
            mailbox(this.from);
        } catch (Exception ex) {
            throw new IllegalArgumentException("GMAIL_FROM must be one valid email address");
        }
        log.info("Gmail email gateway configured");
    }

    public NotificationGateway.Result send(String destination, String subject, String message) {
        return send(destination, subject, message, null);
    }

    public NotificationGateway.Result send(String destination, String subject, String message,
            String html) {
        String stage = "BUILD_MESSAGE";
        String accessToken = null;
        Integer responseStatus = null;
        try {
            String raw = encodeMessage(destination, subject, message, html);
            String body = json.writeValueAsString(Map.of("raw", raw));

            stage = "REFRESH_TOKEN";
            accessToken = accessToken();

            // Do not retry an ambiguous send (timeout, 5xx, or malformed success).
            stage = "SEND_HTTP";
            HttpRequest request = HttpRequest.newBuilder(sendUri)
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + accessToken)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            responseStatus = response.statusCode();
            int status = responseStatus;
            stage = "PROCESS_RESPONSE";
            log.info("Notification provider response: provider=GMAIL, httpStatus={}", status);

            if (status >= 200 && status < 300) {
                String id = json.readTree(response.body()).path("id").asText("");
                if (id.isBlank() || id.length() > 255) {
                    return result("UNKNOWN", "MISSING_PROVIDER_ID", null);
                }
                return result("ACCEPTED", "HTTP_" + status, id);
            }
            if (status == 401) {
                // Invalidate only the token this request actually used.
                // The next request obtains a fresh token; no blind send retry.
                invalidate(accessToken);
            }
            if (status == 429) {
                return result("PENDING", "RATE_LIMITED", null);
            }
            if (status == 403 && rateLimited(response.body())) {
                return result("PENDING", "RATE_LIMITED", null);
            }
            if (status >= 500 || status == 408) {
                return result("UNKNOWN", "HTTP_" + status, null);
            }
            return result("FAILED", "HTTP_" + status, null);

        } catch (TokenFailure ex) {
            log.warn("Gmail token refresh rejected: code={}", ex.code);
            return result(ex.retryable ? "PENDING" : "FAILED", ex.code, null);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Gmail request interrupted: stage={}", stage);
            return result("SEND_HTTP".equals(stage) || "PROCESS_RESPONSE".equals(stage)
                    ? "UNKNOWN"
                    : "FAILED", "INTERRUPTED", null);
        } catch (Exception ex) {
            // Never log ex.getMessage(), the request/response body, addresses or OTPs.
            log.error("Gmail gateway failed: stage={}, httpStatus={}, exception={}",
                    stage, responseStatus, ex.getClass().getName());
            if ("BUILD_MESSAGE".equals(stage)) {
                return result("FAILED", "INVALID_MESSAGE", null);
            }
            if ("REFRESH_TOKEN".equals(stage)) {
                return result("PENDING", "TOKEN_UNAVAILABLE", null);
            }
            return result("UNKNOWN", "UNCONFIRMED", null);
        }
    }

    private synchronized String accessToken() throws Exception {
        if (cachedAccessToken != null && Instant.now().isBefore(refreshAt)) {
            return cachedAccessToken;
        }
        String body = "grant_type=refresh_token"
                + "&client_id=" + enc(clientId)
                + "&client_secret=" + enc(clientSecret)
                + "&refresh_token=" + enc(refreshToken);

        HttpRequest request = HttpRequest.newBuilder(tokenUri)
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            // Token request has not sent an email; a future retry is safe for 429/5xx.
            throw new TokenFailure("TOKEN_HTTP_" + status,
                    status == 429 || status == 408 || status >= 500);
        }

        var parsed = json.readTree(response.body());
        String fresh = parsed.path("access_token").asText("");
        long expires = parsed.path("expires_in").asLong(0L);
        if (fresh.isBlank() || fresh.indexOf('\r') >= 0 || fresh.indexOf('\n') >= 0
                || expires <= 0) {
            throw new TokenFailure("INVALID_TOKEN_RESPONSE", false);
        }
        // Renew before expiry; cap unexpected lifetimes and retain a safety margin.
        long ttl = Math.min(expires, 86400L);
        cachedAccessToken = fresh;
        refreshAt = Instant.now().plusSeconds(ttl - Math.min(60L, ttl / 2));
        return fresh;
    }

    private synchronized void invalidate(String usedToken) {
        if (usedToken != null && usedToken.equals(cachedAccessToken)) {
            cachedAccessToken = null;
            refreshAt = Instant.EPOCH;
        }
    }

    private String encodeMessage(String destination, String subject, String text, String html) throws Exception {
        if (subject == null || subject.indexOf('\r') >= 0 || subject.indexOf('\n') >= 0
                || text == null) {
            throw new IllegalArgumentException("Invalid email content");
        }
        MimeMessage mail = new MimeMessage(Session.getInstance(new Properties()));
        InternetAddress sender = mailbox(from);
        sender.setPersonal("Mitra Bank Demo", StandardCharsets.UTF_8.name());
        mail.setFrom(sender);
        mail.setRecipient(Message.RecipientType.TO, mailbox(destination));
        mail.setSubject(subject, StandardCharsets.UTF_8.name());
        if (html == null) {
            mail.setText(text, StandardCharsets.UTF_8.name());
        } else {
            MimeBodyPart plainPart = new MimeBodyPart();
            plainPart.setText(text, StandardCharsets.UTF_8.name());
            MimeBodyPart htmlPart = new MimeBodyPart();
            htmlPart.setContent(html, "text/html; charset=UTF-8");
            MimeMultipart alternative = new MimeMultipart("alternative");
            alternative.addBodyPart(plainPart);
            alternative.addBodyPart(htmlPart);
            mail.setContent(alternative);
        }
        mail.setSentDate(new Date());
        mail.saveChanges();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        mail.writeTo(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
    }

    private static InternetAddress mailbox(String value) throws Exception {
        if (value == null || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) {
            throw new IllegalArgumentException("Invalid email address");
        }
        String address = value.trim();
        InternetAddress[] parsed = InternetAddress.parse(address, true);
        if (parsed.length != 1 || parsed[0].isGroup()
                || !address.equals(parsed[0].getAddress()) || !address.contains("@")) {
            throw new IllegalArgumentException("Expected one mailbox");
        }
        parsed[0].validate();
        return parsed[0];
    }

    private boolean rateLimited(String responseBody) {
        try {
            for (var entry : json.readTree(responseBody).path("error").path("errors")) {
                String reason = entry.path("reason").asText("");
                if ("rateLimitExceeded".equals(reason) || "userRateLimitExceeded".equals(reason)) {
                    return true;
                }
            }
        } catch (Exception ignored) {
            // A malformed error must not make a rejected email appear accepted.
        }
        return false;
    }

    private static String required(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Configure all Gmail OAuth credentials and sender");
        }
        return value.trim();
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static NotificationGateway.Result result(String status, String code, String id) {
        return new NotificationGateway.Result(status, code, id);
    }

    private static final class TokenFailure extends Exception {
        final String code;
        final boolean retryable;

        TokenFailure(String code, boolean retryable) {
            super(code);
            this.code = code;
            this.retryable = retryable;
        }
    }
}
