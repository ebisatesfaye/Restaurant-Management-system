package com.restaurant.controller;

import com.restaurant.util.ApiException;
import com.restaurant.util.HttpUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Shared HTTP handler base providing CORS support and centralized exception-to-JSON mapping.
 */
public abstract class BaseController implements HttpHandler {

    @Override
    public final void handle(HttpExchange exchange) throws IOException {
        if (HttpUtil.handlePreflight(exchange)) {
            return;
        }
        try {
            String method = exchange.getRequestMethod().toUpperCase();
            String path = HttpUtil.getNormalizedPath(exchange);
            route(exchange, method, path);
        } catch (ApiException e) {
            HttpUtil.sendError(exchange, e.getStatusCode(), e.getMessage());
        } catch (SQLException e) {
            System.err.println("Database error [" + e.getSQLState() + "]: " + e.getMessage());
            HttpUtil.sendError(exchange, 500, "A database error occurred while processing your request");
        } catch (Exception e) {
            System.err.println("Unexpected server error: " + e.getMessage());
            HttpUtil.sendError(exchange, 500, "Internal server error");
        } finally {
            exchange.close();
        }
    }

    protected abstract void route(HttpExchange exchange, String method, String path) throws Exception;

    protected void methodNotAllowed(HttpExchange exchange) throws IOException {
        HttpUtil.sendError(exchange, 405, "HTTP method not allowed for this endpoint");
    }
}
