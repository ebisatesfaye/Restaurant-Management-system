package com.restaurant.controller;

import com.restaurant.model.Reservation;
import com.restaurant.service.ReservationService;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.HttpUtil;
import com.restaurant.util.JsonUtil;
import com.restaurant.util.ValidationUtil;
import com.sun.net.httpserver.HttpExchange;

import java.util.Map;

/**
 * REST endpoints for table reservations and booking history (/api/reservations/*).
 */
public class ReservationController extends BaseController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @Override
    protected void route(HttpExchange exchange, String method, String path) throws Exception {
        AuthContext actor = HttpUtil.requireAuth(exchange);

        if ("/api/reservations".equals(path)) {
            if ("POST".equals(method)) {
                Reservation input = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), Reservation.class);
                Reservation created = reservationService.create(input, actor);
                HttpUtil.sendJson(exchange, 201, created);
                return;
            }
            if ("GET".equals(method)) {
                Map<String, String> query = HttpUtil.parseQueryParams(exchange);
                String status = query.get("status");
                Integer restaurantId = ValidationUtil.parseOptionalPositiveInt(query.get("restaurantId"), "restaurantId");
                String rawLimit = query.get("limit");
                String rawPage = query.get("page");
                Integer limit = (rawLimit != null && !rawLimit.isBlank()) || (rawPage != null && !rawPage.isBlank())
                        ? ValidationUtil.clampLimit(rawLimit, 50, 200)
                        : null;
                Integer offset = limit != null ? ValidationUtil.parseOffset(rawPage, rawLimit, 50, 200) : null;
                HttpUtil.sendJson(exchange, 200, reservationService.list(actor, status, restaurantId, limit, offset));
                return;
            }
            methodNotAllowed(exchange);
            return;
        }

        String prefix = "/api/reservations/";
        if (path.startsWith(prefix)) {
            String[] segments = path.substring(prefix.length()).split("/");
            if (segments.length == 1) {
                int reservationId = ValidationUtil.parsePositiveInt(segments[0], "Reservation ID");
                if ("GET".equals(method)) {
                    HttpUtil.sendJson(exchange, 200, reservationService.getById(reservationId, actor));
                    return;
                }
                if ("DELETE".equals(method)) {
                    reservationService.delete(reservationId, actor);
                    HttpUtil.sendMessage(exchange, 200, "Reservation deleted successfully");
                    return;
                }
                methodNotAllowed(exchange);
                return;
            }

            if (segments.length == 2 && "status".equals(segments[1])) {
                int reservationId = ValidationUtil.parsePositiveInt(segments[0], "Reservation ID");
                if ("PUT".equals(method) || "PATCH".equals(method)) {
                    StatusRequest req = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), StatusRequest.class);
                    Reservation updated = reservationService.updateStatus(reservationId, req.status, actor);
                    HttpUtil.sendJson(exchange, 200, updated);
                    return;
                }
                methodNotAllowed(exchange);
                return;
            }
        }

        throw ApiException.notFound("Reservation endpoint not found");
    }

    private static class StatusRequest {
        String status;
    }
}
