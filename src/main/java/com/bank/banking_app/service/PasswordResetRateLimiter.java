package com.bank.banking_app.service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Single-instance defense in depth; database cooldown and attempt limits remain
 * authoritative.
 */
@Component
public class PasswordResetRateLimiter {
    private static final int MAX_KEYS = 4096;
    private final Map<String, Window> windows = new HashMap<>();

    private record Window(Instant until, int count) {
    }

    public synchronized boolean allow(String key, int limit, long seconds) {
        Instant now = Instant.now();
        windows.entrySet().removeIf(entry -> !entry.getValue().until().isAfter(now));
        Window window = windows.get(key);
        if (window == null) {
            if (windows.size() >= MAX_KEYS)
                return false;
            windows.put(key, new Window(now.plusSeconds(seconds), 1));
            return true;
        }
        if (window.count() >= limit)
            return false;
        windows.put(key, new Window(window.until(), window.count() + 1));
        return true;
    }
}
