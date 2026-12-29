package com.restaurant.controller;

import com.restaurant.model.User;
import com.restaurant.service.UserService;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.HttpUtil;
import com.restaurant.util.JsonUtil;
import com.restaurant.util.ValidationUtil;
import com.sun.net.httpserver.HttpExchange;

import java.util.Map;

/**
 * REST endpoints for administrator user management (/api/users/*).
 */
public class UserController extends BaseController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @Override
    protected void route(HttpExchange exchange, String method, String path) throws Exception {
        AuthContext actor = HttpUtil.requireRole(exchange, "ADMIN");

        if ("/api/users".equals(path)) {
            if ("GET".equals(method)) {
                Map<String, String> query = HttpUtil.parseQueryParams(exchange);
                String rawLimit = query.get("limit");
                String rawPage = query.get("page");
                Integer limit = (rawLimit != null && !rawLimit.isBlank()) || (rawPage != null && !rawPage.isBlank())
                        ? ValidationUtil.clampLimit(rawLimit, 50, 200)
                        : null;
                Integer offset = limit != null ? ValidationUtil.parseOffset(rawPage, rawLimit, 50, 200) : null;
                HttpUtil.sendJson(exchange, 200, userService.listAll(limit, offset));
                return;
            }
            if ("POST".equals(method)) {
                CreateUserRequest req = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), CreateUserRequest.class);
                User created = userService.createUser(req.fullName, req.email, req.password, req.role);
                HttpUtil.sendJson(exchange, 201, created);
                return;
            }
            methodNotAllowed(exchange);
            return;
        }

        String prefix = "/api/users/";
        if (path.startsWith(prefix)) {
            String rest = path.substring(prefix.length());
            if (!rest.contains("/")) {
                int userId = ValidationUtil.parsePositiveInt(rest, "User ID");
                if ("PUT".equals(method)) {
                    UpdateUserRequest req = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), UpdateUserRequest.class);
                    User updated = userService.updateUser(userId, req.fullName, req.role, actor);
                    HttpUtil.sendJson(exchange, 200, updated);
                    return;
                }
                if ("DELETE".equals(method)) {
                    userService.deleteUser(userId, actor);
                    HttpUtil.sendMessage(exchange, 200, "User deleted successfully");
                    return;
                }
                methodNotAllowed(exchange);
                return;
            }
        }

        throw ApiException.notFound("User endpoint not found");
    }

    private static class CreateUserRequest {
        String fullName;
        String email;
        String password;
        String role;
    }

    private static class UpdateUserRequest {
        String fullName;
        String role;
    }
}
