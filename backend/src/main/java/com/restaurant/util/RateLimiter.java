package com.restaurant.util;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Lightweight in-memory sliding-window rate limiter keyed by client identifier (e.g., IP).
 */
public class RateLimiter {

    private final int maxRequests;
    private final Duration window;
    private final Map<String, Deque<Instant>> buckets = new ConcurrentHashMap<>();
    private final AtomicLong checkCount = new AtomicLong(0);

    public RateLimiter(int maxRequests, Duration window) {
        this.maxRequests = maxRequests;
        this.window = window;
    }

    /**
     * Checks whether the key is allowed to make a request and records the attempt if allowed.
     */
    public boolean allow(String key) {
        return allow(key, Instant.now());
    }

    public boolean allow(String key, Instant now) {
        String safeKey = (key == null || key.isBlank()) ? "unknown" : key;
        Instant cutoff = now.minus(window);

        if (checkCount.incrementAndGet() % 200 == 0) {
            pruneStale(cutoff);
        }

        Deque<Instant> timestamps = buckets.computeIfAbsent(safeKey, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    public void checkAllowed(String key, String message) {
        if (!allow(key)) {
            throw ApiException.tooManyRequests(message);
        }
    }

    public void clear() {
        buckets.clear();
        checkCount.set(0);
    }

    private void pruneStale(Instant cutoff) {
        buckets.entrySet().removeIf(entry -> {
            Deque<Instant> timestamps = entry.getValue();
            synchronized (timestamps) {
                while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
                    timestamps.pollFirst();
                }
                return timestamps.isEmpty();
            }
        });
    }
}
