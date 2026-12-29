package com.restaurant.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Server-side input validation and parsing utilities.
 */
public final class ValidationUtil {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9](?:[A-Za-z0-9+_.-]*[A-Za-z0-9])?@(?:[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?\\.)+[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^[0-9+\\-()\\s]{6,40}$");
    private static final Set<String> VALID_ROLES = Set.of("ADMIN", "MANAGER", "CUSTOMER");
    private static final Set<String> VALID_STATUSES = Set.of("PENDING", "CONFIRMED", "CANCELLED");

    private ValidationUtil() {
    }

    public static String requireNonBlank(String value, String fieldName, int maxLength) {
        if (value == null || value.trim().isEmpty()) {
            throw ApiException.badRequest(fieldName + " is required");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw ApiException.badRequest(fieldName + " must be at most " + maxLength + " characters");
        }
        return trimmed;
    }

    public static String optionalText(String value, String fieldName, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw ApiException.badRequest(fieldName + " must be at most " + maxLength + " characters");
        }
        return trimmed;
    }

    public static String validateEmail(String rawEmail) {
        String email = requireNonBlank(rawEmail, "Email", 160).toLowerCase(Locale.ROOT);
        int atIdx = email.indexOf('@');
        if (atIdx <= 0 || email.substring(0, atIdx).contains("..") || !EMAIL_PATTERN.matcher(email).matches()) {
            throw ApiException.badRequest("Invalid email address format");
        }
        return email;
    }

    public static String validatePassword(String password) {
        if (password == null || password.isEmpty()) {
            throw ApiException.badRequest("Password is required");
        }
        if (password.length() < 6 || password.length() > 128) {
            throw ApiException.badRequest("Password must be between 6 and 128 characters");
        }
        return password;
    }

    public static String validatePhone(String rawPhone) {
        String phone = requireNonBlank(rawPhone, "Phone", 40);
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw ApiException.badRequest("Invalid phone number format");
        }
        return phone;
    }

    public static LocalTime parseTime(String rawTime, String fieldName) {
        String text = requireNonBlank(rawTime, fieldName, 16);
        try {
            if (text.length() == 5) {
                return LocalTime.parse(text, DateTimeFormatter.ofPattern("HH:mm"));
            }
            return LocalTime.parse(text, DateTimeFormatter.ofPattern("HH:mm:ss"));
        } catch (DateTimeParseException e) {
            throw ApiException.badRequest(fieldName + " must be in HH:mm or HH:mm:ss format");
        }
    }

    public static LocalDate parseDate(String rawDate, String fieldName) {
        String text = requireNonBlank(rawDate, fieldName, 16);
        try {
            return LocalDate.parse(text, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException e) {
            throw ApiException.badRequest(fieldName + " must be in YYYY-MM-DD format");
        }
    }

    public static int parsePositiveInt(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest(fieldName + " is required");
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value <= 0) {
                throw ApiException.badRequest(fieldName + " must be a positive integer");
            }
            return value;
        } catch (NumberFormatException e) {
            throw ApiException.badRequest(fieldName + " must be a valid integer");
        }
    }

    public static int requireRange(Integer value, int min, int max, String fieldName) {
        if (value == null) {
            throw ApiException.badRequest(fieldName + " is required");
        }
        if (value < min || value > max) {
            throw ApiException.badRequest(fieldName + " must be between " + min + " and " + max);
        }
        return value;
    }

    public static BigDecimal requirePositivePrice(BigDecimal price, String fieldName) {
        if (price == null) {
            throw ApiException.badRequest(fieldName + " is required");
        }
        if (price.compareTo(BigDecimal.ZERO) <= 0 || price.compareTo(new BigDecimal("999999.99")) > 0) {
            throw ApiException.badRequest(fieldName + " must be greater than 0 and at most 999999.99");
        }
        return price;
    }

    public static String validateRole(String rawRole) {
        String role = requireNonBlank(rawRole, "Role", 20).toUpperCase(Locale.ROOT);
        if (!VALID_ROLES.contains(role)) {
            throw ApiException.badRequest("Role must be ADMIN, MANAGER, or CUSTOMER");
        }
        return role;
    }

    public static String validateReservationStatus(String rawStatus) {
        String status = requireNonBlank(rawStatus, "Status", 20).toUpperCase(Locale.ROOT);
        if (!VALID_STATUSES.contains(status)) {
            throw ApiException.badRequest("Status must be PENDING, CONFIRMED, or CANCELLED");
        }
        return status;
    }

    public static Integer parseOptionalPositiveInt(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return parsePositiveInt(raw, fieldName);
    }

    public static int clampLimit(String rawLimit, int defaultLimit, int maxLimit) {
        if (rawLimit == null || rawLimit.isBlank()) {
            return defaultLimit;
        }
        int parsed = parsePositiveInt(rawLimit, "limit");
        return Math.min(parsed, maxLimit);
    }

    public static int parseOffset(String rawPage, String rawLimit, int defaultLimit, int maxLimit) {
        if (rawPage == null || rawPage.isBlank()) {
            return 0;
        }
        int page = parsePositiveInt(rawPage, "page");
        int limit = clampLimit(rawLimit, defaultLimit, maxLimit);
        return (page - 1) * limit;
    }
}
