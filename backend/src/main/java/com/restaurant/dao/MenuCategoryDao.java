package com.restaurant.dao;

import com.restaurant.config.DatabaseConfig;
import com.restaurant.model.MenuCategory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC data access object for the menu_categories table.
 */
public class MenuCategoryDao {

    public List<MenuCategory> findByRestaurantId(int restaurantId) throws SQLException {
        String sql = "SELECT mc.id, mc.restaurant_id, mc.name, mc.description, r.name AS restaurant_name "
                + "FROM menu_categories mc "
                + "JOIN restaurants r ON r.id = mc.restaurant_id "
                + "WHERE mc.restaurant_id = ? "
                + "ORDER BY mc.id ASC";
        List<MenuCategory> categories = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, restaurantId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    categories.add(mapRow(rs));
                }
            }
        }
        return categories;
    }

    public Optional<MenuCategory> findById(int id) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            return findById(conn, id);
        }
    }

    private Optional<MenuCategory> findById(Connection conn, int id) throws SQLException {
        String sql = "SELECT mc.id, mc.restaurant_id, mc.name, mc.description, r.name AS restaurant_name "
                + "FROM menu_categories mc "
                + "JOIN restaurants r ON r.id = mc.restaurant_id "
                + "WHERE mc.id = ?";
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

    public boolean existsByRestaurantAndName(int restaurantId, String name, Integer excludeId) throws SQLException {
        String sql = "SELECT 1 FROM menu_categories WHERE restaurant_id = ? AND LOWER(name) = LOWER(?)"
                + (excludeId != null ? " AND id <> ?" : "");
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, restaurantId);
            stmt.setString(2, name);
            if (excludeId != null) {
                stmt.setInt(3, excludeId);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public MenuCategory create(MenuCategory category) throws SQLException {
        String sql = "INSERT INTO menu_categories (restaurant_id, name, description) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, category.getRestaurantId());
            stmt.setString(2, category.getName());
            stmt.setString(3, category.getDescription());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    return findById(conn, id).orElseThrow(() -> new SQLException("Created category could not be loaded"));
                }
            }
            throw new SQLException("Failed to retrieve generated category ID");
        }
    }

    public boolean update(MenuCategory category) throws SQLException {
        String sql = "UPDATE menu_categories SET restaurant_id = ?, name = ?, description = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, category.getRestaurantId());
            stmt.setString(2, category.getName());
            stmt.setString(3, category.getDescription());
            stmt.setInt(4, category.getId());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean deleteById(int id) throws SQLException {
        String sql = "DELETE FROM menu_categories WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        }
    }

    private MenuCategory mapRow(ResultSet rs) throws SQLException {
        MenuCategory c = new MenuCategory();
        c.setId(rs.getInt("id"));
        c.setRestaurantId(rs.getInt("restaurant_id"));
        c.setName(rs.getString("name"));
        c.setDescription(rs.getString("description"));
        c.setRestaurantName(rs.getString("restaurant_name"));
        return c;
    }
}
