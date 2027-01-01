package com.restaurant.controller;

import com.restaurant.config.EnvConfig;
import com.restaurant.model.User;
import com.restaurant.service.AuthService;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.HttpUtil;
import com.restaurant.util.JsonUtil;
import com.restaurant.util.RateLimiter;
import com.sun.net.httpserver.HttpExchange;

import java.time.Duration;
import java.util.Map;

/**
 * REST endpoints for authentication (/api/auth/*).
 */
public class AuthController extends BaseController {

    private final AuthService authService;
    private final RateLimiter loginLimiter = new RateLimiter(
            EnvConfig.getInt("LOGIN_RATE_LIMIT_PER_MIN", "login.rate.limit", 20, 1, 10000),
            Duration.ofMinutes(1)
    );
    private final RateLimiter registerLimiter = new RateLimiter(
            EnvConfig.getInt("REGISTER_RATE_LIMIT_PER_MIN", "register.rate.limit", 10, 1, 10000),
            Duration.ofMinutes(1)
    );

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Override
    protected void route(HttpExchange exchange, String method, String path) throws Exception {
        switch (path) {
            case "/api/auth/register":
                if (!"POST".equals(method)) {
                    methodNotAllowed(exchange);
                    return;
                }
                registerLimiter.checkAllowed(
                        HttpUtil.getClientIp(exchange),
                        "Too many registration attempts. Please try again later."
                );
                RegisterRequest reg = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), RegisterRequest.class);
                Map<String, Object> regResult = authService.register(reg.fullName, reg.email, reg.password);
                HttpUtil.sendJson(exchange, 201, regResult);
                return;

            case "/api/auth/login":
                if (!"POST".equals(method)) {
                    methodNotAllowed(exchange);
                    return;
                }
                loginLimiter.checkAllowed(
                        HttpUtil.getClientIp(exchange),
                        "Too many login attempts. Please wait a minute and try again."
                );
                LoginRequest login = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), LoginRequest.class);
                Map<String, Object> loginResult = authService.login(login.email, login.password);
                HttpUtil.sendJson(exchange, 200, loginResult);
                return;

            case "/api/auth/logout":
                if (!"POST".equals(method)) {
                    methodNotAllowed(exchange);
                    return;
                }
                AuthContext logoutCtx = HttpUtil.requireAuth(exchange);
                authService.logout(logoutCtx.getToken());
                HttpUtil.sendMessage(exchange, 200, "Logged out successfully");
                return;

            case "/api/auth/me":
                if ("GET".equals(method)) {
                    AuthContext meCtx = HttpUtil.requireAuth(exchange);
                    User currentUser = authService.getCurrentUser(meCtx);
                    HttpUtil.sendJson(exchange, 200, currentUser);
                    return;
                }
                if ("PUT".equals(method)) {
                    AuthContext meCtx = HttpUtil.requireAuth(exchange);
                    ProfileUpdateRequest req = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), ProfileUpdateRequest.class);
                    User updated = authService.updateProfile(meCtx, req.fullName, req.phone, req.address, req.bio);
                    HttpUtil.sendJson(exchange, 200, updated);
                    return;
                }
                if ("DELETE".equals(method)) {
                    AuthContext delCtx = HttpUtil.requireAuth(exchange);
                    DeleteAccountRequest delReq = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), DeleteAccountRequest.class);
                    authService.deleteOwnAccount(delCtx, delReq.currentPassword);
                    HttpUtil.sendMessage(exchange, 200, "Account deleted successfully");
                    return;
                }
                methodNotAllowed(exchange);
                return;

            case "/api/auth/me/summary":
                if (!"GET".equals(method)) {
                    methodNotAllowed(exchange);
                    return;
                }
                AuthContext sumCtx = HttpUtil.requireAuth(exchange);
                HttpUtil.sendJson(exchange, 200, authService.getProfileSummary(sumCtx));
                return;

            case "/api/auth/change-email":
                if (!"POST".equals(method)) {
                    methodNotAllowed(exchange);
                    return;
                }
                AuthContext emailCtx = HttpUtil.requireAuth(exchange);
                ChangeEmailRequest emailReq = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), ChangeEmailRequest.class);
                User emailUpdated = authService.changeEmail(emailCtx, emailReq.newEmail, emailReq.currentPassword);
                HttpUtil.sendJson(exchange, 200, emailUpdated);
                return;

            case "/api/auth/change-password":
                if (!"POST".equals(method)) {
                    methodNotAllowed(exchange);
                    return;
                }
                AuthContext pwdCtx = HttpUtil.requireAuth(exchange);
                ChangePasswordRequest pwdReq = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), ChangePasswordRequest.class);
                authService.changePassword(pwdCtx, pwdReq.currentPassword, pwdReq.newPassword);
                HttpUtil.sendMessage(exchange, 200, "Password updated successfully");
                return;

            default:
                throw ApiException.notFound("Authentication endpoint not found");
        }
    }

    private static class RegisterRequest {
        String fullName;
        String email;
        String password;
    }

    private static class LoginRequest {
        String email;
        String password;
    }

    private static class ProfileUpdateRequest {
        String fullName;
        String phone;
        String address;
        String bio;
    }

    private static class ChangeEmailRequest {
        String newEmail;
        String currentPassword;
    }

    private static class ChangePasswordRequest {
        String currentPassword;
        String newPassword;
    }

    private static class DeleteAccountRequest {
        String currentPassword;
    }
}
