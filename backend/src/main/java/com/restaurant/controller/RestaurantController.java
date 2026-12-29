package com.restaurant.controller;

import com.restaurant.model.Restaurant;
import com.restaurant.service.RestaurantService;
import com.restaurant.util.ApiException;
import com.restaurant.util.HttpUtil;
import com.restaurant.util.JsonUtil;
import com.restaurant.util.ValidationUtil;
import com.sun.net.httpserver.HttpExchange;

import java.util.Map;

/**
 * REST endpoints for restaurants and nested restaurant resources (/api/restaurants/*).
 */
public class RestaurantController extends BaseController {

    private final RestaurantService restaurantService;
    private final MenuController menuController;
    private final ReviewController reviewController;

    public RestaurantController(
            RestaurantService restaurantService,
            MenuController menuController,
            ReviewController reviewController) {
        this.restaurantService = restaurantService;
        this.menuController = menuController;
        this.reviewController = reviewController;
    }

    @Override
    protected void route(HttpExchange exchange, String method, String path) throws Exception {
        if ("/api/restaurants".equals(path)) {
            if ("GET".equals(method)) {
                Map<String, String> query = HttpUtil.parseQueryParams(exchange);
                String rawLimit = query.get("limit");
                String rawPage = query.get("page");
                Integer limit = (rawLimit != null && !rawLimit.isBlank()) || (rawPage != null && !rawPage.isBlank())
                        ? ValidationUtil.clampLimit(rawLimit, 50, 200)
                        : null;
                Integer offset = limit != null ? ValidationUtil.parseOffset(rawPage, rawLimit, 50, 200) : null;
                HttpUtil.sendJson(exchange, 200, restaurantService.listAll(query.get("search"), limit, offset));
                return;
            }
            if ("POST".equals(method)) {
                HttpUtil.requireRole(exchange, "ADMIN", "MANAGER");
                Restaurant input = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), Restaurant.class);
                Restaurant created = restaurantService.create(input);
                HttpUtil.sendJson(exchange, 201, created);
                return;
            }
            methodNotAllowed(exchange);
            return;
        }

        String prefix = "/api/restaurants/";
        if (path.startsWith(prefix)) {
            String[] segments = path.substring(prefix.length()).split("/");
            if (segments.length == 1) {
                int restaurantId = ValidationUtil.parsePositiveInt(segments[0], "Restaurant ID");
                if ("GET".equals(method)) {
                    HttpUtil.sendJson(exchange, 200, restaurantService.getById(restaurantId));
                    return;
                }
                if ("PUT".equals(method)) {
                    HttpUtil.requireRole(exchange, "ADMIN", "MANAGER");
                    Restaurant input = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), Restaurant.class);
                    HttpUtil.sendJson(exchange, 200, restaurantService.update(restaurantId, input));
                    return;
                }
                if ("DELETE".equals(method)) {
                    HttpUtil.requireRole(exchange, "ADMIN", "MANAGER");
                    restaurantService.delete(restaurantId);
                    HttpUtil.sendMessage(exchange, 200, "Restaurant deleted successfully");
                    return;
                }
                methodNotAllowed(exchange);
                return;
            }

            if (segments.length == 2) {
                int restaurantId = ValidationUtil.parsePositiveInt(segments[0], "Restaurant ID");
                if ("categories".equals(segments[1])) {
                    if ("GET".equals(method)) {
                        menuController.handleListCategoriesByRestaurant(exchange, restaurantId);
                        return;
                    }
                    methodNotAllowed(exchange);
                    return;
                }
                if ("menu".equals(segments[1])) {
                    if ("GET".equals(method)) {
                        menuController.handleGetFullMenu(exchange, restaurantId);
                        return;
                    }
                    methodNotAllowed(exchange);
                    return;
                }
                if ("reviews".equals(segments[1])) {
                    if ("GET".equals(method)) {
                        reviewController.handleListByRestaurant(exchange, restaurantId);
                        return;
                    }
                    methodNotAllowed(exchange);
                    return;
                }
            }
        }

        throw ApiException.notFound("Restaurant endpoint not found");
    }
}
