package com.restaurant;

import com.restaurant.model.User;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.JsonUtil;
import com.restaurant.util.PasswordUtil;
import com.restaurant.util.RateLimiter;
import com.restaurant.util.TokenManager;
import com.restaurant.util.ValidationUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class CoreUnitTest {

    @AfterEach
    void cleanupTokens() {
        TokenManager.clearAll();
    }

    @Test
    void passwordHashingAndVerification() {
        String raw = "SecretPass@123";
        String hash1 = PasswordUtil.hashPassword(raw);
        String hash2 = PasswordUtil.hashPassword(raw);

        assertNotEquals(hash1, hash2, "Each password hash should use a unique random salt");
        assertTrue(hash1.startsWith("PBKDF2$65536$"));
        assertTrue(PasswordUtil.verifyPassword(raw, hash1));
        assertTrue(PasswordUtil.verifyPassword(raw, hash2));
        assertFalse(PasswordUtil.verifyPassword("WrongPass", hash1));
        assertFalse(PasswordUtil.verifyPassword(raw, "corrupted$hash"));
    }

    @Test
    void tokenManagerLifecycle() {
        User user = new User(10, "Test Customer", "test@example.com", "hashed", "CUSTOMER", "2026-12-29T00:00:00Z");
        String token = TokenManager.issueToken(user);

        AuthContext ctx = TokenManager.validateToken(token);
        assertEquals(10, ctx.getUserId());
        assertEquals("CUSTOMER", ctx.getRole());
        assertTrue(ctx.hasRole("CUSTOMER", "ADMIN"));
        assertFalse(ctx.hasRole("ADMIN"));

        TokenManager.revokeToken(token);
        ApiException ex = assertThrows(ApiException.class, () -> TokenManager.validateToken(token));
        assertEquals(401, ex.getStatusCode());
    }

    @Test
    void userWithoutPasswordOmitsPasswordFromJson() {
        User user = new User(1, "Admin User", "admin@restaurant.com", "PBKDF2$secret", "ADMIN", "2026-12-29T00:00:00Z");
        String json = JsonUtil.toJson(user.withoutPassword());

        assertFalse(json.contains("PBKDF2$secret"));
        assertFalse(json.contains("\"password\""));
        assertTrue(json.contains("admin@restaurant.com"));
    }

    @Test
    void validationRulesEnforced() {
        assertEquals("user@example.com", ValidationUtil.validateEmail("  USER@Example.COM "));
        assertThrows(ApiException.class, () -> ValidationUtil.validateEmail("bad-email"));
        assertThrows(ApiException.class, () -> ValidationUtil.validateEmail("a..b@example.com"));
        assertThrows(ApiException.class, () -> ValidationUtil.validateEmail(".abc@example.com"));
        assertThrows(ApiException.class, () -> ValidationUtil.validatePassword("12345"));
        assertEquals("ADMIN", ValidationUtil.validateRole("admin"));
        assertThrows(ApiException.class, () -> ValidationUtil.validateRole("SUPERUSER"));
        assertEquals("CONFIRMED", ValidationUtil.validateReservationStatus("confirmed"));
        assertThrows(ApiException.class, () -> ValidationUtil.validateReservationStatus("UNKNOWN"));
        assertEquals(LocalDate.of(2027, 1, 15), ValidationUtil.parseDate("2027-01-15", "Date"));
        assertEquals(LocalTime.of(19, 30), ValidationUtil.parseTime("19:30", "Time"));
        assertEquals(new BigDecimal("14.50"), ValidationUtil.requirePositivePrice(new BigDecimal("14.50"), "Price"));
        assertThrows(ApiException.class, () -> ValidationUtil.requirePositivePrice(BigDecimal.ZERO, "Price"));
        assertThrows(ApiException.class, () -> ValidationUtil.requireRange(0, 1, 50, "Guests"));
        assertThrows(ApiException.class, () -> ValidationUtil.parsePositiveInt("abc", "ID"));
    }

    @Test
    void tokenManagerPurgesExpiredTokens() {
        User user = new User(11, "Expiring User", "exp@example.com", "hashed", "CUSTOMER", "2026-12-29T00:00:00Z");
        String expiredToken = TokenManager.issueToken(user, Duration.ofMillis(-10));
        String activeToken = TokenManager.issueToken(user, Duration.ofMinutes(5));

        int removed = TokenManager.purgeExpired();
        assertEquals(1, removed);
        assertEquals(1, TokenManager.activeSessionCount());
        assertThrows(ApiException.class, () -> TokenManager.validateToken(expiredToken));
        assertEquals(11, TokenManager.validateToken(activeToken).getUserId());
    }

    @Test
    void rateLimiterEnforcesSlidingWindow() {
        RateLimiter limiter = new RateLimiter(2, Duration.ofSeconds(60));
        Instant t0 = Instant.parse("2026-12-29T12:00:00Z");

        assertTrue(limiter.allow("127.0.0.1", t0));
        assertTrue(limiter.allow("127.0.0.1", t0.plusSeconds(10)));
        assertFalse(limiter.allow("127.0.0.1", t0.plusSeconds(20)));
        // Different IP is unaffected
        assertTrue(limiter.allow("10.0.0.5", t0.plusSeconds(20)));
        // After window elapses, allowed again
        assertTrue(limiter.allow("127.0.0.1", t0.plusSeconds(61)));
    }
}
