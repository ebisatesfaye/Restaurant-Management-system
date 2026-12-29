package com.restaurant.dao;

import com.restaurant.config.DatabaseConfig;
import com.restaurant.model.MenuItem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC data access object for the menu_items table.
 */
public class MenuItemDao {

    private static final String BASE_SELECT =
            "SELECT mi.id, mi.category_id, mi.name, mi.description, mi.price, mi.availability, "
                    + "mc.name AS category_name, mc.restaurant_id "
                    + "FROM menu_items mi "
                    + "JOIN menu_categories mc ON mc.id = mi.category_id ";

    public List<MenuItem> findByCategoryId(int categoryId) throws SQLException {
        String sql = BASE_SELECT + "WHERE mi.category_id = ? ORDER BY mi.id ASC";
        List<MenuItem> items = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, categoryId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    items.add(mapRow(rs));
                }
            }
        }
        return items;
    }

    public List<MenuItem> findByRestaurantId(int restaurantId) throws SQLException {
        String sql = BASE_SELECT + "WHERE mc.restaurant_id = ? ORDER BY mc.id ASC, mi.id ASC";
        List<MenuItem> items = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, restaurantId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    items.add(mapRow(rs));
                }
            }
        }
        return items;
    }

    public Optional<MenuItem> findById(int id) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            return findById(conn, id);
        }
    }

    private Optional<MenuItem> findById(Connection conn, int id) throws SQLException {
        String sql = BASE_SELECT + "WHERE mi.id = ?";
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

    public MenuItem create(MenuItem item) throws SQLException {
        String sql = "INSERT INTO menu_items (category_id, name, description, price, availability) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, item.getCategoryId());
            stmt.setString(2, item.getName());
            stmt.setString(3, item.getDescription());
            stmt.setBigDecimal(4, item.getPrice());
            stmt.setBoolean(5, Boolean.TRUE.equals(item.getAvailability()));
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    return findById(conn, id).orElseThrow(() -> new SQLException("Created menu item could not be loaded"));
                }
            }
            throw new SQLException("Failed to retrieve generated menu item ID");
        }
    }

    public boolean update(MenuItem item) throws SQLException {
        String sql = "UPDATE menu_items SET category_id = ?, name = ?, description = ?, price = ?, availability = ? "
                + "WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, item.getCategoryId());
            stmt.setString(2, item.getName());
            stmt.setString(3, item.getDescription());
            stmt.setBigDecimal(4, item.getPrice());
            stmt.setBoolean(5, Boolean.TRUE.equals(item.getAvailability()));
            stmt.setInt(6, item.getId());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean updateAvailability(int id, boolean availability) throws SQLException {
        String sql = "UPDATE menu_items SET availability = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setBoolean(1, availability);
            stmt.setInt(2, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean deleteById(int id) throws SQLException {
        String sql = "DELETE FROM menu_items WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        }
    }

    private MenuItem mapRow(ResultSet rs) throws SQLException {
        MenuItem item = new MenuItem();
        item.setId(rs.getInt("id"));
        item.setCategoryId(rs.getInt("category_id"));
        item.setName(rs.getString("name"));
        item.setDescription(rs.getString("description"));
        item.setPrice(rs.getBigDecimal("price"));
        item.setAvailability(rs.getBoolean("availability"));
        item.setCategoryName(rs.getString("category_name"));
        item.setRestaurantId(rs.getInt("restaurant_id"));
        return item;
    }
}
