package com.restaurant.util;

import com.restaurant.config.EnvConfig;
import com.restaurant.model.User;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Manages active Bearer session tokens in memory with expiration and revocation.
 */
public final class TokenManager {

    private static final int DEFAULT_TOKEN_TTL_HOURS = 24;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Map<String, AuthContext> ACTIVE_SESSIONS = new ConcurrentHashMap<>();
    private static final AtomicLong OP_COUNTER = new AtomicLong(0);

    private TokenManager() {
    }

    public static String issueToken(User user) {
        int ttlHours = EnvConfig.getInt("TOKEN_TTL_HOURS", "token.ttl.hours", DEFAULT_TOKEN_TTL_HOURS, 1, 720);
        return issueToken(user, Duration.ofHours(ttlHours));
    }

    public static String issueToken(User user, Duration ttl) {
        if (OP_COUNTER.incrementAndGet() % 100 == 0) {
            purgeExpired();
        }
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        AuthContext context = new AuthContext(
                token,
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                Instant.now().plus(ttl)
        );
        ACTIVE_SESSIONS.put(token, context);
        return token;
    }

    public static AuthContext validateToken(String token) {
        if (token == null || token.isBlank()) {
            throw ApiException.unauthorized("Authentication token is required");
        }
        AuthContext context = ACTIVE_SESSIONS.get(token);
        if (context == null) {
            throw ApiException.unauthorized("Invalid or expired session token");
        }
        if (context.isExpired()) {
            ACTIVE_SESSIONS.remove(token);
            throw ApiException.unauthorized("Session token has expired");
        }
        return context;
    }

    public static void revokeToken(String token) {
        if (token != null && !token.isBlank()) {
            ACTIVE_SESSIONS.remove(token);
        }
    }

    public static void revokeUserTokens(int userId) {
        ACTIVE_SESSIONS.entrySet().removeIf(entry -> entry.getValue().getUserId() == userId);
    }

    public static void revokeUserTokensExcept(int userId, String keepToken) {
        ACTIVE_SESSIONS.entrySet().removeIf(entry ->
                entry.getValue().getUserId() == userId && !entry.getKey().equals(keepToken));
    }

    public static void updateUserSessions(User user) {
        ACTIVE_SESSIONS.replaceAll((token, existing) -> {
            if (existing.getUserId() == user.getId()) {
                return new AuthContext(
                        token,
                        user.getId(),
                        user.getFullName(),
                        user.getEmail(),
                        user.getRole(),
                        existing.getExpiresAt()
                );
            }
            return existing;
        });
    }

    public static int purgeExpired() {
        Instant now = Instant.now();
        int before = ACTIVE_SESSIONS.size();
        ACTIVE_SESSIONS.entrySet().removeIf(entry -> now.isAfter(entry.getValue().getExpiresAt()));
        return Math.max(0, before - ACTIVE_SESSIONS.size());
    }

    public static int activeSessionCount() {
        return ACTIVE_SESSIONS.size();
    }

    public static void clearAll() {
        ACTIVE_SESSIONS.clear();
        OP_COUNTER.set(0);
    }
}
