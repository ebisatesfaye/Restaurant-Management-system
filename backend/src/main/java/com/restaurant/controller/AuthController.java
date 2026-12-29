package com.restaurant.controller;

import com.restaurant.model.User;
import com.restaurant.service.AuthService;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.HttpUtil;
import com.restaurant.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

import java.util.Map;

/**
 * REST endpoints for authentication (/api/auth/*).
 */
public class AuthController extends BaseController {

    private final AuthService authService;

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
                RegisterRequest reg = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), RegisterRequest.class);
                Map<String, Object> regResult = authService.register(reg.fullName, reg.email, reg.password);
                HttpUtil.sendJson(exchange, 201, regResult);
                return;

            case "/api/auth/login":
                if (!"POST".equals(method)) {
                    methodNotAllowed(exchange);
                    return;
                }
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
                if (!"GET".equals(method)) {
                    methodNotAllowed(exchange);
                    return;
                }
                AuthContext meCtx = HttpUtil.requireAuth(exchange);
                User currentUser = authService.getCurrentUser(meCtx);
                HttpUtil.sendJson(exchange, 200, currentUser);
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
}
