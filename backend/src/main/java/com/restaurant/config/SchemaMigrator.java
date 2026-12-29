package com.restaurant.config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Ensures optional incremental schema columns exist on already-initialized databases.
 */
public final class SchemaMigrator {

    private SchemaMigrator() {
    }

    public static void ensureUserProfileColumns() {
        try (Connection conn = DatabaseConfig.getConnection()) {
            addColumnIfMissing(conn, "users", "phone", "VARCHAR(40) DEFAULT NULL AFTER role");
            addColumnIfMissing(conn, "users", "address", "VARCHAR(255) DEFAULT NULL AFTER phone");
            addColumnIfMissing(conn, "users", "bio", "TEXT DEFAULT NULL AFTER address");
        } catch (SQLException e) {
            System.err.println("Warning: Could not verify user profile schema columns ("
                    + e.getSQLState() + "): " + e.getMessage());
        }
    }

    private static void addColumnIfMissing(Connection conn, String table, String column, String definition)
            throws SQLException {
        if (columnExists(conn, table, column)) {
            return;
        }
        String ddl = "ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition;
        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(ddl);
            System.out.println("Applied schema migration: added " + table + "." + column);
        }
    }

    private static boolean columnExists(Connection conn, String table, String column) throws SQLException {
        String sql = "SELECT 1 FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ? LIMIT 1";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, table);
            stmt.setString(2, column);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }
}
