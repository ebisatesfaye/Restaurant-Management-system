package com.restaurant.controller;

import com.restaurant.util.ApiException;
import com.restaurant.util.HttpUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Locale;

/**
 * Shared HTTP handler base providing CORS support and centralized exception-to-JSON mapping.
 */
public abstract class BaseController implements HttpHandler {

    @Override
    public final void handle(HttpExchange exchange) throws IOException {
        try {
            if (HttpUtil.handlePreflight(exchange)) {
                return;
            }
            String method = exchange.getRequestMethod().toUpperCase();
            if ("HEAD".equals(method)) {
                method = "GET";
            }
            String path = HttpUtil.getNormalizedPath(exchange);
            route(exchange, method, path);
        } catch (ApiException e) {
            sendError(exchange, e.getStatusCode(), e.getMessage());
        } catch (SQLException e) {
            System.err.println("Database error [" + e.getSQLState() + "]: " + e.getMessage());
            e.printStackTrace(System.err);
            sendError(exchange, 500, "A database error occurred while processing your request");
        } catch (Exception e) {
            if (isClientDisconnect(e)) {
                return;
            }
            logUnexpectedServerError(e);
            sendError(exchange, 500, "Internal server error");
        } finally {
            exchange.close();
        }
    }

    private static void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        try {
            HttpUtil.sendError(exchange, statusCode, message);
        } catch (IOException e) {
            if (isClientDisconnect(e)) {
                return;
            }
            logUnexpectedServerError(e);
            throw e;
        }
    }

    static boolean isClientDisconnect(Throwable throwable) {
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            String message = current.getMessage();
            if (message == null) {
                continue;
            }
            String normalizedMessage = message.toLowerCase(Locale.ROOT);
            if (normalizedMessage.contains("broken pipe")
                    || normalizedMessage.contains("connection reset")
                    || normalizedMessage.contains("stream closed")) {
                return true;
            }
        }
        return false;
    }

    private static void logUnexpectedServerError(Throwable throwable) {
        System.err.println("Unexpected server error [" + throwable.getClass().getName() + "]: "
                + throwable.getMessage());
        throwable.printStackTrace(System.err);
    }

    protected abstract void route(HttpExchange exchange, String method, String path) throws Exception;

    protected void methodNotAllowed(HttpExchange exchange) throws IOException {
        HttpUtil.sendError(exchange, 405, "HTTP method not allowed for this endpoint");
    }
}
