package com.restaurant.service;

import com.restaurant.dao.UserDao;
import com.restaurant.model.User;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.PasswordUtil;
import com.restaurant.util.TokenManager;
import com.restaurant.util.ValidationUtil;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles user registration, login, logout, and authenticated session lookup.
 */
public class AuthService {

    private final UserDao userDao;

    public AuthService(UserDao userDao) {
        this.userDao = userDao;
    }

    public Map<String, Object> register(String rawFullName, String rawEmail, String rawPassword) throws SQLException {
        String fullName = ValidationUtil.requireNonBlank(rawFullName, "Full name", 120);
        String email = ValidationUtil.validateEmail(rawEmail);
        String password = ValidationUtil.validatePassword(rawPassword);

        if (userDao.findByEmail(email).isPresent()) {
            throw ApiException.badRequest("An account with this email already exists");
        }

        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPassword(PasswordUtil.hashPassword(password));
        // Public registration always creates CUSTOMER accounts for security.
        user.setRole("CUSTOMER");

        User created = userDao.create(user);
        String token = TokenManager.issueToken(created);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("message", "Registration successful");
        result.put("token", token);
        result.put("user", created.withoutPassword());
        return result;
    }

    public Map<String, Object> login(String rawEmail, String rawPassword) throws SQLException {
        String email = ValidationUtil.validateEmail(rawEmail);
        if (rawPassword == null || rawPassword.isEmpty()) {
            throw ApiException.badRequest("Password is required");
        }

        User user = userDao.findByEmail(email)
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));

        if (!PasswordUtil.verifyPassword(rawPassword, user.getPassword())) {
            throw ApiException.unauthorized("Invalid email or password");
        }

        String token = TokenManager.issueToken(user);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("message", "Login successful");
        result.put("token", token);
        result.put("user", user.withoutPassword());
        return result;
    }

    public void logout(String token) {
        TokenManager.revokeToken(token);
    }

    public User getCurrentUser(AuthContext authContext) throws SQLException {
        return userDao.findById(authContext.getUserId())
                .map(User::withoutPassword)
                .orElseThrow(() -> ApiException.notFound("User account not found"));
    }

    public User updateProfile(AuthContext authContext, String rawFullName) throws SQLException {
        User existing = userDao.findById(authContext.getUserId())
                .orElseThrow(() -> ApiException.notFound("User account not found"));
        return updateProfile(authContext, rawFullName, existing.getPhone(), existing.getAddress(), existing.getBio());
    }

    public User updateProfile(
            AuthContext authContext,
            String rawFullName,
            String rawPhone,
            String rawAddress,
            String rawBio) throws SQLException {
        String fullName = ValidationUtil.requireNonBlank(rawFullName, "Full name", 120);
        String phone = normalizeOptionalPhone(rawPhone);
        String address = normalizeOptional(rawAddress, "Address", 255);
        String bio = normalizeOptional(rawBio, "Bio", 1000);

        if (!userDao.updateProfile(authContext.getUserId(), fullName, phone, address, bio)) {
            throw ApiException.notFound("User account not found");
        }
        User updated = userDao.findById(authContext.getUserId())
                .orElseThrow(() -> ApiException.notFound("User account not found"));
        TokenManager.updateUserSessions(updated);
        return updated.withoutPassword();
    }

    public User changeEmail(AuthContext authContext, String rawNewEmail, String currentPassword) throws SQLException {
        if (currentPassword == null || currentPassword.isEmpty()) {
            throw ApiException.badRequest("Current password is required to change your email");
        }
        String newEmail = ValidationUtil.validateEmail(rawNewEmail);

        User user = userDao.findById(authContext.getUserId())
                .orElseThrow(() -> ApiException.notFound("User account not found"));
        if (!PasswordUtil.verifyPassword(currentPassword, user.getPassword())) {
            throw ApiException.unauthorized("Current password is incorrect");
        }
        if (user.getEmail().equalsIgnoreCase(newEmail)) {
            throw ApiException.badRequest("New email must be different from your current email");
        }
        if (userDao.findByEmail(newEmail).isPresent()) {
            throw ApiException.conflict("Another account is already using this email address");
        }

        userDao.updateEmail(user.getId(), newEmail);
        User updated = userDao.findById(user.getId())
                .orElseThrow(() -> ApiException.notFound("User account not found"));
        TokenManager.updateUserSessions(updated);
        return updated.withoutPassword();
    }

    public void changePassword(AuthContext authContext, String currentPassword, String newPassword) throws SQLException {
        if (currentPassword == null || currentPassword.isEmpty()) {
            throw ApiException.badRequest("Current password is required");
        }
        String validatedNew = ValidationUtil.validatePassword(newPassword);
        if (currentPassword.equals(validatedNew)) {
            throw ApiException.badRequest("New password must be different from your current password");
        }

        User user = userDao.findById(authContext.getUserId())
                .orElseThrow(() -> ApiException.notFound("User account not found"));
        if (!PasswordUtil.verifyPassword(currentPassword, user.getPassword())) {
            throw ApiException.unauthorized("Current password is incorrect");
        }

        userDao.updatePassword(user.getId(), PasswordUtil.hashPassword(validatedNew));
        // Revoke other active sessions for this user while keeping the current session alive.
        TokenManager.revokeUserTokensExcept(user.getId(), authContext.getToken());
    }

    public Map<String, Object> getProfileSummary(AuthContext authContext) throws SQLException {
        User user = userDao.findById(authContext.getUserId())
                .orElseThrow(() -> ApiException.notFound("User account not found"));
        Map<String, Object> summary = new LinkedHashMap<>(userDao.getActivitySummary(user.getId()));
        summary.put("userId", user.getId());
        summary.put("role", user.getRole());
        summary.put("createdAt", user.getCreatedAt());
        return summary;
    }

    public void deleteOwnAccount(AuthContext authContext, String currentPassword) throws SQLException {
        if (currentPassword == null || currentPassword.isEmpty()) {
            throw ApiException.badRequest("Current password is required to delete your account");
        }
        User user = userDao.findById(authContext.getUserId())
                .orElseThrow(() -> ApiException.notFound("User account not found"));
        if (!PasswordUtil.verifyPassword(currentPassword, user.getPassword())) {
            throw ApiException.unauthorized("Current password is incorrect");
        }
        if ("ADMIN".equals(user.getRole()) && userDao.countByRole("ADMIN") <= 1) {
            throw ApiException.badRequest("Cannot delete the last remaining administrator account");
        }
        if (!userDao.deleteById(user.getId())) {
            throw ApiException.notFound("User account not found");
        }
        TokenManager.revokeUserTokens(user.getId());
    }

    private String normalizeOptionalPhone(String rawPhone) {
        if (rawPhone == null || rawPhone.trim().isEmpty()) {
            return null;
        }
        return ValidationUtil.validatePhone(rawPhone);
    }

    private String normalizeOptional(String value, String fieldName, int maxLength) {
        String text = ValidationUtil.optionalText(value, fieldName, maxLength);
        return text.isEmpty() ? null : text;
    }
}
