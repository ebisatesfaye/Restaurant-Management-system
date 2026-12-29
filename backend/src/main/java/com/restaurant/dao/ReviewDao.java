package com.restaurant.dao;

import com.restaurant.config.DatabaseConfig;
import com.restaurant.model.Review;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC data access object for the reviews table.
 */
public class ReviewDao {

    private static final String BASE_SELECT =
            "SELECT rv.id, rv.user_id, rv.restaurant_id, rv.rating, rv.comment, rv.created_at, "
                    + "u.full_name AS user_name, rest.name AS restaurant_name "
                    + "FROM reviews rv "
                    + "JOIN users u ON u.id = rv.user_id "
                    + "JOIN restaurants rest ON rest.id = rv.restaurant_id ";

    public Review create(Review review) throws SQLException {
        String sql = "INSERT INTO reviews (user_id, restaurant_id, rating, comment) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, review.getUserId());
            stmt.setInt(2, review.getRestaurantId());
            stmt.setInt(3, review.getRating());
            stmt.setString(4, review.getComment());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    return findById(conn, id).orElseThrow(() -> new SQLException("Created review could not be loaded"));
                }
            }
            throw new SQLException("Failed to retrieve generated review ID");
        }
    }

    public Optional<Review> findById(int id) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            return findById(conn, id);
        }
    }

    private Optional<Review> findById(Connection conn, int id) throws SQLException {
        String sql = BASE_SELECT + "WHERE rv.id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    public boolean existsByUserAndRestaurant(int userId, int restaurantId) throws SQLException {
        String sql = "SELECT 1 FROM reviews WHERE user_id = ? AND restaurant_id = ? LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            stmt.setInt(2, restaurantId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean update(int id, int rating, String comment) throws SQLException {
        String sql = "UPDATE reviews SET rating = ?, comment = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, rating);
            stmt.setString(2, comment);
            stmt.setInt(3, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean deleteById(int id) throws SQLException {
        String sql = "DELETE FROM reviews WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public List<Review> findByRestaurantId(int restaurantId) throws SQLException {
        String sql = BASE_SELECT + "WHERE rv.restaurant_id = ? ORDER BY rv.created_at DESC, rv.id DESC";
        List<Review> reviews = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, restaurantId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    reviews.add(mapRow(rs));
                }
            }
        }
        return reviews;
    }

    public List<Review> findRecent(int limit) throws SQLException {
        return findRecent(limit, 0);
    }

    public List<Review> findRecent(int limit, int offset) throws SQLException {
        String sql = BASE_SELECT + "ORDER BY rv.created_at DESC, rv.id DESC LIMIT ? OFFSET ?";
        List<Review> reviews = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, limit);
            stmt.setInt(2, offset);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    reviews.add(mapRow(rs));
                }
            }
        }
        return reviews;
    }

    public double getAverageRating(int restaurantId) throws SQLException {
        String sql = "SELECT ROUND(COALESCE(AVG(rating), 0), 2) FROM reviews WHERE restaurant_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, restaurantId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0.0;
            }
        }
    }

    private Review mapRow(ResultSet rs) throws SQLException {
        Review rv = new Review();
        rv.setId(rs.getInt("id"));
        rv.setUserId(rs.getInt("user_id"));
        rv.setRestaurantId(rs.getInt("restaurant_id"));
        rv.setRating(rs.getInt("rating"));
        rv.setComment(rs.getString("comment"));
        Timestamp ts = rs.getTimestamp("created_at");
        rv.setCreatedAt(ts != null ? ts.toInstant().toString() : null);
        rv.setUserName(rs.getString("user_name"));
        rv.setRestaurantName(rs.getString("restaurant_name"));
        return rv;
    }
}
