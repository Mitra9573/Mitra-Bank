package com.bank.banking_app.notification;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Twilio Verify adapter. Never logs credentials, recipients, codes or response
 * bodies.
 */
@Service
public class TwilioVerificationService {
    private static final Logger log = LoggerFactory.getLogger(TwilioVerificationService.class);
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json;
    private final String accountSid;
    private final String token;
    private final String serviceSid;

    public TwilioVerificationService(ObjectMapper json,
            @Value("${app.notifications.twilio-sid:}") String accountSid,
            @Value("${app.notifications.twilio-token:}") String token,
            @Value("${app.notifications.twilio-verify-service:}") String serviceSid) {
        this.json = json;
        this.accountSid = accountSid;
        this.token = token;
        this.serviceSid = serviceSid;
    }

    public boolean configured() {
        return accountSid.matches("AC[0-9a-fA-F]{32}")
                && token.matches("[0-9a-fA-F]{32}")
                && serviceSid.matches("VA[0-9a-fA-F]{32}");
    }

    /**
     * Returns the exact provider verification SID or null on any unconfirmed start.
     */
    public String start(String phone) {
        JsonNode result = post("/Verifications", "To=" + enc(phone) + "&Channel=sms");
        if (result == null || !"pending".equals(result.path("status").asText("")))
            return null;
        String sid = result.path("sid").asText("");
        if (!sid.matches("VE[0-9a-fA-F]{32}")
                || !serviceSid.equals(result.path("service_sid").asText(""))
                || !accountSid.equals(result.path("account_sid").asText(""))
                || !phone.equals(result.path("to").asText("")))
            return null;
        return sid;
    }

    public enum CheckResult {
        APPROVED, INVALID, UNAVAILABLE
    }

    /**
     * Use To + Code (supported by the limited trial), then require the
     * returned verification SID, account, service and phone to match the
     * reservation.
     */
    public CheckResult check(String verificationSid, String phone, String code) {
        if (!verificationSid.matches("VE[0-9a-fA-F]{32}")
                || !code.matches("[0-9]{6}"))
            return CheckResult.UNAVAILABLE;
        JsonNode result = post("/VerificationCheck",
                "To=" + enc(phone) + "&Code=" + enc(code));
        if (result == null
                || !verificationSid.equals(result.path("sid").asText(""))
                || !serviceSid.equals(result.path("service_sid").asText(""))
                || !accountSid.equals(result.path("account_sid").asText(""))
                || !phone.equals(result.path("to").asText("")))
            return CheckResult.UNAVAILABLE;
        if ("approved".equals(result.path("status").asText(""))
                && result.path("valid").asBoolean(false))
            return CheckResult.APPROVED;
        if ("pending".equals(result.path("status").asText("")))
            return CheckResult.INVALID;
        return CheckResult.UNAVAILABLE;
    }

    private JsonNode post(String path, String body) {
        if (!configured())
            return null;
        try {
            String basic = Base64.getEncoder().encodeToString(
                    (accountSid + ":" + token).getBytes(StandardCharsets.UTF_8));
            HttpRequest request = HttpRequest.newBuilder(
                    URI.create("https://verify.twilio.com/v2/Services/" + serviceSid + path))
                    .timeout(Duration.ofSeconds(12))
                    .header("Authorization", "Basic " + basic)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Twilio Verify operation={} httpStatus={}", path, response.statusCode());
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                return null;
            return json.readTree(response.body());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Twilio Verify request interrupted");
            return null;
        } catch (IOException | RuntimeException ex) {
            log.warn("Twilio Verify request outcome unavailable: {}", ex.getClass().getSimpleName());
            return null;
        }
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
