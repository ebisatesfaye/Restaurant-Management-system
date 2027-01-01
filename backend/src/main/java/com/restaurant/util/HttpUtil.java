package com.restaurant.util;

import com.restaurant.config.EnvConfig;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * HTTP request parsing, CORS, and JSON response utilities for HttpServer.
 */
public final class HttpUtil {

    private static final int DEFAULT_MAX_BODY_BYTES = 1024 * 1024; // 1 MB

    private HttpUtil() {
    }

    public static void addCorsHeaders(HttpExchange exchange) {
        String allowedOrigin = EnvConfig.get("CORS_ALLOWED_ORIGIN", "cors.allowed.origin", "*");
        Headers headers = exchange.getResponseHeaders();
        headers.set("Access-Control-Allow-Origin", allowedOrigin);
        headers.set("Access-Control-Allow-Methods", "GET, HEAD, POST, PUT, PATCH, DELETE, OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type, Authorization");
        headers.set("Access-Control-Expose-Headers", "X-Total-Count");
    }

    public static boolean handlePreflight(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange);
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            return true;
        }
        return false;
    }

    public static String readRequestBody(HttpExchange exchange) throws IOException {
        int maxBodyBytes = EnvConfig.getInt(
                "MAX_REQUEST_BODY_BYTES",
                "max.request.body.bytes",
                DEFAULT_MAX_BODY_BYTES,
                1024,
                50 * 1024 * 1024
        );
        try (InputStream is = exchange.getRequestBody();
             ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[4096];
            int total = 0;
            int read;
            while ((read = is.read(chunk)) != -1) {
                total += read;
                if (total > maxBodyBytes) {
                    throw ApiException.badRequest("Request payload exceeds maximum allowed size");
                }
                buffer.write(chunk, 0, read);
            }
            return buffer.toString(StandardCharsets.UTF_8);
        }
    }

    public static void sendBytes(HttpExchange exchange, int statusCode, String contentType, byte[] bytes)
            throws IOException {
        addCorsHeaders(exchange);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        if ("HEAD".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.getResponseHeaders().set("Content-Length", Integer.toString(bytes.length));
            exchange.sendResponseHeaders(statusCode, -1);
            return;
        }
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    public static void sendRedirect(HttpExchange exchange, String location) throws IOException {
        addCorsHeaders(exchange);
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(302, -1);
    }

    public static void sendJson(HttpExchange exchange, int statusCode, Object data) throws IOException {
        byte[] bytes = JsonUtil.toJson(data).getBytes(StandardCharsets.UTF_8);
        sendBytes(exchange, statusCode, "application/json; charset=UTF-8", bytes);
    }

    public static void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", statusCode);
        body.put("error", message);
        sendJson(exchange, statusCode, body);
    }

    public static void sendMessage(HttpExchange exchange, int statusCode, String message) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", statusCode);
        body.put("message", message);
        sendJson(exchange, statusCode, body);
    }

    public static String extractBearerToken(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw ApiException.unauthorized("Missing or invalid Authorization Bearer header");
        }
        String token = header.substring("Bearer ".length()).trim();
        if (token.isEmpty()) {
            throw ApiException.unauthorized("Authentication token is required");
        }
        return token;
    }

    public static AuthContext requireAuth(HttpExchange exchange) {
        String token = extractBearerToken(exchange);
        return TokenManager.validateToken(token);
    }

    public static AuthContext requireRole(HttpExchange exchange, String... roles) {
        AuthContext ctx = requireAuth(exchange);
        if (!ctx.hasRole(roles)) {
            throw ApiException.forbidden("You do not have permission to perform this action");
        }
        return ctx;
    }

    public static Map<String, String> parseQueryParams(HttpExchange exchange) {
        Map<String, String> params = new HashMap<>();
        String query = exchange.getRequestURI().getRawQuery();
        if (query == null || query.isBlank()) {
            return params;
        }
        for (String pair : query.split("&")) {
            if (pair.isBlank()) {
                continue;
            }
            int idx = pair.indexOf('=');
            String key = idx > 0 ? decode(pair.substring(0, idx)) : decode(pair);
            String val = idx > 0 && pair.length() > idx + 1 ? decode(pair.substring(idx + 1)) : "";
            params.put(key, val);
        }
        return params;
    }

    public static String getClientIp(HttpExchange exchange) {
        String forwarded = exchange.getRequestHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        if (exchange.getRemoteAddress() != null && exchange.getRemoteAddress().getAddress() != null) {
            return exchange.getRemoteAddress().getAddress().getHostAddress();
        }
        return "unknown";
    }

    public static String getNormalizedPath(HttpExchange exchange) {
        String path = exchange.getRequestURI().getPath();
        if (path == null || path.isEmpty()) {
            return "/";
        }
        if (path.length() > 1 && path.endsWith("/")) {
            return path.substring(0, path.length() - 1);
        }
        return path;
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
