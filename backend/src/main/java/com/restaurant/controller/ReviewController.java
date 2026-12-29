package com.restaurant.controller;

import com.restaurant.model.Review;
import com.restaurant.service.ReviewService;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.HttpUtil;
import com.restaurant.util.JsonUtil;
import com.restaurant.util.ValidationUtil;
import com.sun.net.httpserver.HttpExchange;

import java.util.Map;

/**
 * REST endpoints for ratings and reviews (/api/reviews and /api/restaurants/{id}/reviews).
 */
public class ReviewController extends BaseController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    public void handleListByRestaurant(HttpExchange exchange, int restaurantId) throws Exception {
        HttpUtil.sendJson(exchange, 200, reviewService.getRestaurantReviews(restaurantId));
    }

    @Override
    protected void route(HttpExchange exchange, String method, String path) throws Exception {
        if ("/api/reviews".equals(path)) {
            if ("POST".equals(method)) {
                AuthContext actor = HttpUtil.requireAuth(exchange);
                Review input = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), Review.class);
                Review created = reviewService.create(input, actor);
                HttpUtil.sendJson(exchange, 201, created);
                return;
            }
            if ("GET".equals(method)) {
                Map<String, String> query = HttpUtil.parseQueryParams(exchange);
                int limit = ValidationUtil.clampLimit(query.get("limit"), 50, 100);
                int offset = ValidationUtil.parseOffset(query.get("page"), query.get("limit"), 50, 100);
                HttpUtil.sendJson(exchange, 200, reviewService.listRecent(limit, offset));
                return;
            }
            methodNotAllowed(exchange);
            return;
        }

        String prefix = "/api/reviews/";
        if (path.startsWith(prefix)) {
            String rest = path.substring(prefix.length());
            if (!rest.contains("/")) {
                int reviewId = ValidationUtil.parsePositiveInt(rest, "Review ID");
                if ("PUT".equals(method)) {
                    AuthContext actor = HttpUtil.requireAuth(exchange);
                    Review input = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), Review.class);
                    HttpUtil.sendJson(exchange, 200, reviewService.update(reviewId, input, actor));
                    return;
                }
                if ("DELETE".equals(method)) {
                    AuthContext actor = HttpUtil.requireAuth(exchange);
                    reviewService.delete(reviewId, actor);
                    HttpUtil.sendMessage(exchange, 200, "Review deleted successfully");
                    return;
                }
                methodNotAllowed(exchange);
                return;
            }
        }

        throw ApiException.notFound("Review endpoint not found");
    }
}
