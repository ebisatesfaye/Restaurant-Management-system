package com.restaurant.dao;

import com.restaurant.config.DatabaseConfig;
import com.restaurant.model.Restaurant;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC data access object for the restaurants table.
 */
public class RestaurantDao {

    private static final String BASE_SELECT =
            "SELECT r.id, r.name, r.description, r.address, r.phone, r.opening_time, r.closing_time, r.created_at, "
                    + "ROUND(COALESCE(AVG(rv.rating), 0), 2) AS average_rating, "
                    + "COUNT(rv.id) AS review_count "
                    + "FROM restaurants r "
                    + "LEFT JOIN reviews rv ON rv.restaurant_id = r.id ";

    public List<Restaurant> findAll(String search) throws SQLException {
        return findAll(search, null, null);
    }

    public List<Restaurant> findAll(String search, Integer limit, Integer offset) throws SQLException {
        List<Restaurant> list = new ArrayList<>();
        boolean hasSearch = search != null && !search.isBlank();
        String sql = BASE_SELECT
                + (hasSearch ? "WHERE LOWER(r.name) LIKE ? OR LOWER(r.address) LIKE ? OR LOWER(r.description) LIKE ? " : "")
                + "GROUP BY r.id ORDER BY r.id ASC"
                + (limit != null ? " LIMIT ? OFFSET ?" : "");

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            int idx = 1;
            if (hasSearch) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                stmt.setString(idx++, pattern);
                stmt.setString(idx++, pattern);
                stmt.setString(idx++, pattern);
            }
            if (limit != null) {
                stmt.setInt(idx++, limit);
                stmt.setInt(idx, offset != null ? offset : 0);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public Optional<Restaurant> findById(int id) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            return findById(conn, id);
        }
    }

    private Optional<Restaurant> findById(Connection conn, int id) throws SQLException {
        String sql = BASE_SELECT + "WHERE r.id = ? GROUP BY r.id";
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

    public boolean existsById(int id) throws SQLException {
        String sql = "SELECT 1 FROM restaurants WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Restaurant create(Restaurant restaurant) throws SQLException {
        String sql = "INSERT INTO restaurants (name, description, address, phone, opening_time, closing_time) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, restaurant.getName());
            stmt.setString(2, restaurant.getDescription());
            stmt.setString(3, restaurant.getAddress());
            stmt.setString(4, restaurant.getPhone());
            stmt.setTime(5, Time.valueOf(restaurant.getOpeningTime()));
            stmt.setTime(6, Time.valueOf(restaurant.getClosingTime()));
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    return findById(conn, id).orElseThrow(() -> new SQLException("Created restaurant could not be loaded"));
                }
            }
            throw new SQLException("Failed to retrieve generated restaurant ID");
        }
    }

    public boolean update(Restaurant restaurant) throws SQLException {
        String sql = "UPDATE restaurants SET name = ?, description = ?, address = ?, phone = ?, "
                + "opening_time = ?, closing_time = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, restaurant.getName());
            stmt.setString(2, restaurant.getDescription());
            stmt.setString(3, restaurant.getAddress());
            stmt.setString(4, restaurant.getPhone());
            stmt.setTime(5, Time.valueOf(restaurant.getOpeningTime()));
            stmt.setTime(6, Time.valueOf(restaurant.getClosingTime()));
            stmt.setInt(7, restaurant.getId());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean deleteById(int id) throws SQLException {
        String sql = "DELETE FROM restaurants WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        }
    }

    private Restaurant mapRow(ResultSet rs) throws SQLException {
        Restaurant r = new Restaurant();
        r.setId(rs.getInt("id"));
        r.setName(rs.getString("name"));
        r.setDescription(rs.getString("description"));
        r.setAddress(rs.getString("address"));
        r.setPhone(rs.getString("phone"));
        r.setOpeningTime(formatTime(rs.getTime("opening_time")));
        r.setClosingTime(formatTime(rs.getTime("closing_time")));
        Timestamp ts = rs.getTimestamp("created_at");
        r.setCreatedAt(ts != null ? ts.toInstant().toString() : null);
        r.setAverageRating(rs.getDouble("average_rating"));
        r.setReviewCount(rs.getInt("review_count"));
        return r;
    }

    private String formatTime(Time time) {
        if (time == null) {
            return null;
        }
        String raw = time.toString();
        return raw.length() >= 5 ? raw.substring(0, 5) : raw;
    }
}
