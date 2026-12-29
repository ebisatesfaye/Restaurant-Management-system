package com.restaurant.dao;

import com.restaurant.config.DatabaseConfig;
import com.restaurant.model.Reservation;

import java.sql.Connection;
import java.sql.Date;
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
 * JDBC data access object for the reservations table.
 */
public class ReservationDao {

    private static final String BASE_SELECT =
            "SELECT r.id, r.user_id, r.restaurant_id, r.reservation_date, r.reservation_time, "
                    + "r.number_of_guests, r.status, r.created_at, "
                    + "u.full_name AS customer_name, u.email AS customer_email, "
                    + "rest.name AS restaurant_name "
                    + "FROM reservations r "
                    + "JOIN users u ON u.id = r.user_id "
                    + "JOIN restaurants rest ON rest.id = r.restaurant_id ";

    public Reservation create(Reservation reservation) throws SQLException {
        String sql = "INSERT INTO reservations (user_id, restaurant_id, reservation_date, reservation_time, number_of_guests, status) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, reservation.getUserId());
            stmt.setInt(2, reservation.getRestaurantId());
            stmt.setDate(3, Date.valueOf(reservation.getReservationDate()));
            stmt.setTime(4, Time.valueOf(reservation.getReservationTime()));
            stmt.setInt(5, reservation.getNumberOfGuests());
            stmt.setString(6, reservation.getStatus());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    return findById(conn, id).orElseThrow(() -> new SQLException("Created reservation could not be loaded"));
                }
            }
            throw new SQLException("Failed to retrieve generated reservation ID");
        }
    }

    public Optional<Reservation> findById(int id) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            return findById(conn, id);
        }
    }

    private Optional<Reservation> findById(Connection conn, int id) throws SQLException {
        String sql = BASE_SELECT + "WHERE r.id = ?";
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

    public boolean existsActiveDuplicate(int userId, int restaurantId, String date, String time) throws SQLException {
        String sql = "SELECT 1 FROM reservations "
                + "WHERE user_id = ? AND restaurant_id = ? AND reservation_date = ? AND reservation_time = ? "
                + "AND status <> 'CANCELLED' LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            stmt.setInt(2, restaurantId);
            stmt.setDate(3, Date.valueOf(date));
            stmt.setTime(4, Time.valueOf(time));
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public List<Reservation> findAll(Integer userIdFilter, String statusFilter, Integer restaurantIdFilter) throws SQLException {
        return findAll(userIdFilter, statusFilter, restaurantIdFilter, null, null);
    }

    public List<Reservation> findAll(
            Integer userIdFilter,
            String statusFilter,
            Integer restaurantIdFilter,
            Integer limit,
            Integer offset) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SELECT).append("WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (userIdFilter != null) {
            sql.append("AND r.user_id = ? ");
            params.add(userIdFilter);
        }
        if (statusFilter != null && !statusFilter.isBlank()) {
            sql.append("AND r.status = ? ");
            params.add(statusFilter);
        }
        if (restaurantIdFilter != null) {
            sql.append("AND r.restaurant_id = ? ");
            params.add(restaurantIdFilter);
        }
        sql.append("ORDER BY r.reservation_date DESC, r.reservation_time DESC, r.id DESC");
        if (limit != null) {
            sql.append(" LIMIT ? OFFSET ?");
            params.add(limit);
            params.add(offset != null ? offset : 0);
        }

        List<Reservation> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                Object param = params.get(i);
                if (param instanceof Integer intVal) {
                    stmt.setInt(i + 1, intVal);
                } else {
                    stmt.setString(i + 1, param.toString());
                }
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public boolean updateStatus(int id, String status) throws SQLException {
        String sql = "UPDATE reservations SET status = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, status);
            stmt.setInt(2, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean deleteById(int id) throws SQLException {
        String sql = "DELETE FROM reservations WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        }
    }

    private Reservation mapRow(ResultSet rs) throws SQLException {
        Reservation r = new Reservation();
        r.setId(rs.getInt("id"));
        r.setUserId(rs.getInt("user_id"));
        r.setRestaurantId(rs.getInt("restaurant_id"));
        Date date = rs.getDate("reservation_date");
        r.setReservationDate(date != null ? date.toString() : null);
        Time time = rs.getTime("reservation_time");
        String timeStr = time != null ? time.toString() : null;
        r.setReservationTime(timeStr != null && timeStr.length() >= 5 ? timeStr.substring(0, 5) : timeStr);
        r.setNumberOfGuests(rs.getInt("number_of_guests"));
        r.setStatus(rs.getString("status"));
        Timestamp ts = rs.getTimestamp("created_at");
        r.setCreatedAt(ts != null ? ts.toInstant().toString() : null);
        r.setCustomerName(rs.getString("customer_name"));
        r.setCustomerEmail(rs.getString("customer_email"));
        r.setRestaurantName(rs.getString("restaurant_name"));
        return r;
    }
}
