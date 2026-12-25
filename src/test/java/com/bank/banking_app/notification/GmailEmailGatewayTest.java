package com.bank.banking_app.notification;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

class GmailEmailGatewayTest {
    private final JsonMapper json = JsonMapper.builder().build();
    private final AtomicInteger tokenCalls = new AtomicInteger();
    private final AtomicInteger sendCalls = new AtomicInteger();
    private final AtomicInteger tokenStatus = new AtomicInteger(200);
    private final AtomicInteger sendStatus = new AtomicInteger(200);
    private final AtomicReference<String> sendBody = new AtomicReference<>("{\"id\":\"test-message-id\"}");
    private final AtomicReference<String> auth = new AtomicReference<>();
    private final AtomicReference<String> sentJson = new AtomicReference<>();
    private final AtomicReference<String> tokenForm = new AtomicReference<>();
    private HttpServer server;
    private GmailEmailGateway gateway;

    @BeforeEach
    void setup() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/token", exchange -> {
            tokenCalls.incrementAndGet();
            tokenForm.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, tokenStatus.get(), tokenStatus.get() == 200
                    ? "{\"access_token\":\"fake-access-token\",\"expires_in\":3600}"
                    : "{\"error\":\"invalid_grant\"}");
        });
        server.createContext("/send", exchange -> {
            sendCalls.incrementAndGet();
            auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            sentJson.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, sendStatus.get(), sendBody.get());
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        gateway = new GmailEmailGateway(HttpClient.newHttpClient(), json,
                "fake-client", "fake-secret", "fake-refresh", "sender@example.test",
                URI.create(base + "/token"), URI.create(base + "/send"));
    }

    @AfterEach
    void cleanup() {
        if (server != null)
            server.stop(0);
    }

    @Test
    void sendsMimeAndReusesAccessToken() throws Exception {
        var first = gateway.send("recipient@example.test", "Test subject", "Code: 123456");
        var second = gateway.send("recipient@example.test", "Second subject", "Another message");
        assertEquals("ACCEPTED", first.status());
        assertEquals("HTTP_200", first.code());
        assertEquals("test-message-id", first.providerId());
        assertEquals("ACCEPTED", second.status());
        assertEquals(1, tokenCalls.get());
        assertEquals(2, sendCalls.get());
        assertEquals("Bearer fake-access-token", auth.get());
        assertTrue(tokenForm.get().contains("grant_type=refresh_token"));
        assertTrue(tokenForm.get().contains("refresh_token=fake-refresh"));

        byte[] mime = Base64.getUrlDecoder().decode(json.readTree(sentJson.get()).path("raw").asText());
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()),
                new ByteArrayInputStream(mime));
        assertEquals("Second subject", message.getSubject());
        assertEquals("recipient@example.test", message.getAllRecipients()[0].toString());
        assertTrue(message.getContent().toString().contains("Another message"));
    }

    @Test
    void tokenFailureDoesNotAttemptEmail() {
        tokenStatus.set(400);
        var result = gateway.send("recipient@example.test", "Test", "Body");
        assertEquals("FAILED", result.status());
        assertEquals("TOKEN_HTTP_400", result.code());
        assertEquals(0, sendCalls.get());
    }

    @Test
    void unauthorizedInvalidatesCacheForNextRequest() {
        sendStatus.set(401);
        assertEquals("FAILED", gateway.send("recipient@example.test", "Test", "Body").status());
        assertEquals(1, sendCalls.get());
        sendStatus.set(200);
        assertEquals("ACCEPTED", gateway.send("recipient@example.test", "Test", "Body").status());
        assertEquals(2, tokenCalls.get());
        assertEquals(2, sendCalls.get());
    }

    @Test
    void rateLimitAndAmbiguousFailureKeepExistingResultContracts() {
        sendStatus.set(429);
        assertEquals("PENDING", gateway.send("recipient@example.test", "Test", "Body").status());
        sendStatus.set(503);
        assertEquals("UNKNOWN", gateway.send("recipient@example.test", "Test", "Body").status());
        assertEquals(2, sendCalls.get()); // no blind retry
        sendStatus.set(200);
        sendBody.set("{}");
        assertEquals("UNKNOWN", gateway.send("recipient@example.test", "Test", "Body").status());
    }

    @Test
    void rejectsHeaderInjectionBeforeNetwork() {
        var result = gateway.send("recipient@example.test\r\nBcc: other@example.test", "Test", "Body");
        assertEquals("FAILED", result.status());
        assertEquals(0, tokenCalls.get());
        assertEquals(0, sendCalls.get());
    }

    private static void respond(HttpExchange exchange, int status, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
