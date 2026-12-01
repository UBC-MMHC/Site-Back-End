package com.ubcmmhcsoftware.feedback.ratelimit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * In-memory fixed-window limiter for anonymous feedback submissions.
 * <p>
 * Nothing is persisted. Client addresses are never kept as-is: each is reduced to an HMAC with a
 * random key generated at startup, so the map can't be turned back into IP addresses and every
 * restart forgets everyone. A global ceiling backs up the per-client limit, because
 * X-Forwarded-For can be spoofed.
 */
@Component
public class FeedbackRateLimiter {

    private final int perClientLimit;
    private final int globalLimit;
    private final Duration window;
    private final Clock clock;
    private final SecretKeySpec hmacKey;

    private final Map<String, Window> clients = new HashMap<>();
    private Window global;

    @Autowired
    public FeedbackRateLimiter(
            @Value("${feedback.rate-limit.per-client:10}") int perClientLimit,
            @Value("${feedback.rate-limit.global:200}") int globalLimit,
            @Value("${feedback.rate-limit.window:PT10M}") Duration window) {
        this(perClientLimit, globalLimit, window, Clock.systemUTC());
    }

    FeedbackRateLimiter(int perClientLimit, int globalLimit, Duration window, Clock clock) {
        this.perClientLimit = perClientLimit;
        this.globalLimit = globalLimit;
        this.window = window;
        this.clock = clock;
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        this.hmacKey = new SecretKeySpec(key, "HmacSHA256");
    }

    /**
     * Records an attempt from {@code clientAddress} and says whether it is allowed.
     */
    public synchronized boolean tryAcquire(String clientAddress) {
        Instant now = clock.instant();
        clients.values().removeIf(w -> w.isExpired(now, window));

        if (global == null || global.isExpired(now, window)) {
            global = new Window(now);
        }
        if (global.count >= globalLimit) {
            return false;
        }

        String key = anonymise(clientAddress == null ? "unknown" : clientAddress);
        Window client = clients.computeIfAbsent(key, k -> new Window(now));
        if (client.count >= perClientLimit) {
            return false;
        }

        client.count++;
        global.count++;
        return true;
    }

    private String anonymise(String clientAddress) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(hmacKey);
            byte[] digest = mac.doFinal(clientAddress.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    private static final class Window {
        private final Instant start;
        private int count;

        private Window(Instant start) {
            this.start = start;
        }

        private boolean isExpired(Instant now, Duration window) {
            return !now.isBefore(start.plus(window));
        }
    }
}
