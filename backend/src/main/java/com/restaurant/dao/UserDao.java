package com.restaurant.dao;

import com.restaurant.config.DatabaseConfig;
import com.restaurant.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * JDBC data access object for the users table.
 */
public class UserDao {

    private static final String SELECT_COLUMNS =
            "SELECT id, full_name, email, password, role, phone, address, bio, created_at FROM users ";

    public Optional<User> findByEmail(String email) throws SQLException {
        String sql = SELECT_COLUMNS + "WHERE email = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    public Optional<User> findById(int id) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            return findById(conn, id);
        }
    }

    private Optional<User> findById(Connection conn, int id) throws SQLException {
        String sql = SELECT_COLUMNS + "WHERE id = ?";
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

    public List<User> findAll() throws SQLException {
        return findAll(null, null);
    }

    public List<User> findAll(Integer limit, Integer offset) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_COLUMNS).append("ORDER BY id ASC");
        if (limit != null) {
            sql.append(" LIMIT ? OFFSET ?");
        }
        List<User> users = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            if (limit != null) {
                stmt.setInt(1, limit);
                stmt.setInt(2, offset != null ? offset : 0);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    users.add(mapRow(rs));
                }
            }
        }
        return users;
    }

    public User create(User user) throws SQLException {
        String sql = "INSERT INTO users (full_name, email, password, role) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, user.getFullName());
            stmt.setString(2, user.getEmail());
            stmt.setString(3, user.getPassword());
            stmt.setString(4, user.getRole());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    return findById(conn, id).orElseThrow(() -> new SQLException("Created user could not be loaded"));
                }
            }
            throw new SQLException("Failed to retrieve generated user ID");
        }
    }

    public boolean updateProfile(int id, String fullName) throws SQLException {
        String sql = "UPDATE users SET full_name = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, fullName);
            stmt.setInt(2, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean updateProfile(int id, String fullName, String phone, String address, String bio) throws SQLException {
        String sql = "UPDATE users SET full_name = ?, phone = ?, address = ?, bio = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, fullName);
            stmt.setString(2, phone);
            stmt.setString(3, address);
            stmt.setString(4, bio);
            stmt.setInt(5, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean updateEmail(int id, String email) throws SQLException {
        String sql = "UPDATE users SET email = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email);
            stmt.setInt(2, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public Map<String, Object> getActivitySummary(int userId) throws SQLException {
        String sql = "SELECT "
                + "(SELECT COUNT(*) FROM reservations WHERE user_id = ?) AS total_reservations, "
                + "(SELECT COALESCE(SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END), 0) FROM reservations WHERE user_id = ?) AS pending_reservations, "
                + "(SELECT COALESCE(SUM(CASE WHEN status = 'CONFIRMED' THEN 1 ELSE 0 END), 0) FROM reservations WHERE user_id = ?) AS confirmed_reservations, "
                + "(SELECT COALESCE(SUM(CASE WHEN status = 'CANCELLED' THEN 1 ELSE 0 END), 0) FROM reservations WHERE user_id = ?) AS cancelled_reservations, "
                + "(SELECT COUNT(*) FROM reviews WHERE user_id = ?) AS total_reviews";
        Map<String, Object> summary = new LinkedHashMap<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            for (int i = 1; i <= 5; i++) {
                stmt.setInt(i, userId);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    summary.put("totalReservations", rs.getInt("total_reservations"));
                    summary.put("pendingReservations", rs.getInt("pending_reservations"));
                    summary.put("confirmedReservations", rs.getInt("confirmed_reservations"));
                    summary.put("cancelledReservations", rs.getInt("cancelled_reservations"));
                    summary.put("totalReviews", rs.getInt("total_reviews"));
                }
            }
        }
        return summary;
    }

    public boolean updatePassword(int id, String hashedPassword) throws SQLException {
        String sql = "UPDATE users SET password = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, hashedPassword);
            stmt.setInt(2, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean update(int id, String fullName, String role) throws SQLException {
        String sql = "UPDATE users SET full_name = ?, role = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, fullName);
            stmt.setString(2, role);
            stmt.setInt(3, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean deleteById(int id) throws SQLException {
        String sql = "DELETE FROM users WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public int countByRole(String role) throws SQLException {
        String sql = "SELECT COUNT(*) FROM users WHERE role = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, role);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("created_at");
        String createdAt = ts != null ? ts.toInstant().toString() : null;
        return new User(
                rs.getInt("id"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("password"),
                rs.getString("role"),
                rs.getString("phone"),
                rs.getString("address"),
                rs.getString("bio"),
                createdAt
        );
    }
}
