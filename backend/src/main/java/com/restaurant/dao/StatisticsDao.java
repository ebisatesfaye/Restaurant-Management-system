package com.restaurant.dao;

import com.restaurant.config.DatabaseConfig;
import com.restaurant.model.Statistics;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * JDBC data access object for aggregate visitor and reservation statistics.
 */
public class StatisticsDao {

    public Statistics getStatistics() throws SQLException {
        String sql = "SELECT "
                + "(SELECT COUNT(*) FROM users) AS total_users, "
                + "(SELECT COUNT(*) FROM restaurants) AS total_restaurants, "
                + "(SELECT COUNT(*) FROM reservations) AS total_reservations, "
                + "(SELECT COALESCE(SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END), 0) FROM reservations) AS pending_reservations, "
                + "(SELECT COALESCE(SUM(CASE WHEN status = 'CONFIRMED' THEN 1 ELSE 0 END), 0) FROM reservations) AS confirmed_reservations, "
                + "(SELECT COALESCE(SUM(CASE WHEN status = 'CANCELLED' THEN 1 ELSE 0 END), 0) FROM reservations) AS cancelled_reservations, "
                + "(SELECT COUNT(*) FROM reviews) AS total_reviews";

        Statistics stats = new Statistics();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            if (rs.next()) {
                stats.setTotalUsers(rs.getInt("total_users"));
                stats.setTotalRestaurants(rs.getInt("total_restaurants"));
                stats.setTotalReservations(rs.getInt("total_reservations"));
                stats.setPendingReservations(rs.getInt("pending_reservations"));
                stats.setConfirmedReservations(rs.getInt("confirmed_reservations"));
                stats.setCancelledReservations(rs.getInt("cancelled_reservations"));
                stats.setTotalReviews(rs.getInt("total_reviews"));
            }
        }
        return stats;
    }
}
