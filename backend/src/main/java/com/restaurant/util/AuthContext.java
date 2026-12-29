package com.restaurant.util;

import java.time.Instant;
import java.util.Arrays;

/**
 * Authenticated user details attached to a validated session token.
 */
public class AuthContext {

    private final String token;
    private final int userId;
    private final String fullName;
    private final String email;
    private final String role;
    private final Instant expiresAt;

    public AuthContext(String token, int userId, String fullName, String email, String role, Instant expiresAt) {
        this.token = token;
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
        this.role = role;
        this.expiresAt = expiresAt;
    }

    public String getToken() {
        return token;
    }

    public int getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }

    public boolean hasRole(String... allowedRoles) {
        return Arrays.stream(allowedRoles).anyMatch(r -> r.equalsIgnoreCase(role));
    }
}
