package com.restaurant.service;

import com.restaurant.dao.RestaurantDao;
import com.restaurant.dao.ReviewDao;
import com.restaurant.model.Restaurant;
import com.restaurant.model.Review;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.ValidationUtil;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Business logic and validation for restaurant ratings and reviews.
 */
public class ReviewService {

    private final ReviewDao reviewDao;
    private final RestaurantDao restaurantDao;

    public ReviewService(ReviewDao reviewDao, RestaurantDao restaurantDao) {
        this.reviewDao = reviewDao;
        this.restaurantDao = restaurantDao;
    }

    public Review create(Review input, AuthContext actor) throws SQLException {
        if (input == null || input.getRestaurantId() == null || input.getRestaurantId() <= 0) {
            throw ApiException.badRequest("Valid restaurantId is required");
        }
        if (!restaurantDao.existsById(input.getRestaurantId())) {
            throw ApiException.notFound("Restaurant not found");
        }

        int rating = ValidationUtil.requireRange(input.getRating(), 1, 5, "Rating");
        String comment = ValidationUtil.requireNonBlank(input.getComment(), "Comment", 2000);

        if (reviewDao.existsByUserAndRestaurant(actor.getUserId(), input.getRestaurantId())) {
            throw ApiException.conflict("You have already reviewed this restaurant. Edit your existing review instead.");
        }

        Review review = new Review();
        review.setUserId(actor.getUserId());
        review.setRestaurantId(input.getRestaurantId());
        review.setRating(rating);
        review.setComment(comment);

        return reviewDao.create(review);
    }

    public Review update(int id, Review input, AuthContext actor) throws SQLException {
        Review existing = reviewDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Review not found"));
        if (existing.getUserId() != actor.getUserId()) {
            throw ApiException.forbidden("You can only edit your own reviews");
        }
        if (input == null) {
            throw ApiException.badRequest("Review data is required");
        }

        int rating = ValidationUtil.requireRange(input.getRating(), 1, 5, "Rating");
        String comment = ValidationUtil.requireNonBlank(input.getComment(), "Comment", 2000);

        reviewDao.update(id, rating, comment);
        return reviewDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Review not found"));
    }

    public void delete(int id, AuthContext actor) throws SQLException {
        Review existing = reviewDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Review not found"));
        if (existing.getUserId() != actor.getUserId() && !actor.hasRole("ADMIN", "MANAGER")) {
            throw ApiException.forbidden("You can only delete your own reviews");
        }
        if (!reviewDao.deleteById(id)) {
            throw ApiException.notFound("Review not found");
        }
    }

    public Map<String, Object> getRestaurantReviews(int restaurantId) throws SQLException {
        Restaurant restaurant = restaurantDao.findById(restaurantId)
                .orElseThrow(() -> ApiException.notFound("Restaurant not found"));
        List<Review> reviews = reviewDao.findByRestaurantId(restaurantId);
        double average = reviewDao.getAverageRating(restaurantId);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("restaurantId", restaurant.getId());
        response.put("restaurantName", restaurant.getName());
        response.put("averageRating", average);
        response.put("reviewCount", reviews.size());
        response.put("reviews", reviews);
        return response;
    }

    public List<Review> listRecent() throws SQLException {
        return listRecent(50, 0);
    }

    public List<Review> listRecent(int limit, int offset) throws SQLException {
        return reviewDao.findRecent(limit, offset);
    }
}
