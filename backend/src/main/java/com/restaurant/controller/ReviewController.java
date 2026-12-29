package com.restaurant.controller;

import com.restaurant.model.Review;
import com.restaurant.service.ReviewService;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.HttpUtil;
import com.restaurant.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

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
                HttpUtil.sendJson(exchange, 200, reviewService.listRecent());
                return;
            }
            methodNotAllowed(exchange);
            return;
        }

        throw ApiException.notFound("Review endpoint not found");
    }
}
