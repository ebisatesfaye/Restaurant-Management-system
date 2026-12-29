package com.restaurant.service;

import com.restaurant.dao.ReservationDao;
import com.restaurant.dao.RestaurantDao;
import com.restaurant.model.Reservation;
import com.restaurant.model.Restaurant;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.ValidationUtil;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Business logic, validation, and role-based checks for table reservations.
 */
public class ReservationService {

    private static final DateTimeFormatter SQL_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final ReservationDao reservationDao;
    private final RestaurantDao restaurantDao;

    public ReservationService(ReservationDao reservationDao, RestaurantDao restaurantDao) {
        this.reservationDao = reservationDao;
        this.restaurantDao = restaurantDao;
    }

    public Reservation create(Reservation input, AuthContext actor) throws SQLException {
        if (input == null || input.getRestaurantId() == null || input.getRestaurantId() <= 0) {
            throw ApiException.badRequest("Valid restaurantId is required");
        }
        Restaurant restaurant = restaurantDao.findById(input.getRestaurantId())
                .orElseThrow(() -> ApiException.notFound("Restaurant not found"));

        LocalDate date = ValidationUtil.parseDate(input.getReservationDate(), "Reservation date");
        LocalDate today = LocalDate.now();
        if (date.isBefore(today)) {
            throw ApiException.badRequest("Reservation date cannot be in the past");
        }

        LocalTime time = ValidationUtil.parseTime(input.getReservationTime(), "Reservation time");
        if (date.equals(today) && time.isBefore(LocalTime.now())) {
            throw ApiException.badRequest("Reservation time cannot be in the past");
        }

        validateWithinOpeningHours(time, restaurant);

        int guests = ValidationUtil.requireRange(input.getNumberOfGuests(), 1, 50, "Number of guests");

        Reservation reservation = new Reservation();
        reservation.setUserId(actor.getUserId());
        reservation.setRestaurantId(restaurant.getId());
        reservation.setReservationDate(date.toString());
        reservation.setReservationTime(time.format(SQL_TIME_FORMAT));
        reservation.setNumberOfGuests(guests);
        reservation.setStatus("PENDING");

        return reservationDao.create(reservation);
    }

    public List<Reservation> list(AuthContext actor, String statusFilter, Integer restaurantIdFilter) throws SQLException {
        String normalizedStatus = null;
        if (statusFilter != null && !statusFilter.isBlank()) {
            normalizedStatus = ValidationUtil.validateReservationStatus(statusFilter);
        }
        Integer userIdFilter = actor.hasRole("ADMIN", "MANAGER") ? null : actor.getUserId();
        return reservationDao.findAll(userIdFilter, normalizedStatus, restaurantIdFilter);
    }

    public Reservation getById(int id, AuthContext actor) throws SQLException {
        Reservation reservation = reservationDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Reservation not found"));
        if (!actor.hasRole("ADMIN", "MANAGER") && reservation.getUserId() != actor.getUserId()) {
            throw ApiException.forbidden("You are not authorized to view this reservation");
        }
        return reservation;
    }

    public Reservation updateStatus(int id, String rawStatus, AuthContext actor) throws SQLException {
        Reservation existing = reservationDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Reservation not found"));
        String targetStatus = ValidationUtil.validateReservationStatus(rawStatus);

        if (!actor.hasRole("ADMIN", "MANAGER")) {
            if (existing.getUserId() != actor.getUserId()) {
                throw ApiException.forbidden("You can only modify your own reservations");
            }
            if (!"CANCELLED".equals(targetStatus)) {
                throw ApiException.forbidden("Customers can only cancel reservations");
            }
        }

        if ("CANCELLED".equals(existing.getStatus()) && "CANCELLED".equals(targetStatus)) {
            throw ApiException.badRequest("Reservation is already cancelled");
        }

        reservationDao.updateStatus(id, targetStatus);
        return reservationDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Reservation not found"));
    }

    public void delete(int id, AuthContext actor) throws SQLException {
        Reservation existing = reservationDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Reservation not found"));
        if (!actor.hasRole("ADMIN", "MANAGER") && existing.getUserId() != actor.getUserId()) {
            throw ApiException.forbidden("You can only delete your own reservations");
        }
        if (!reservationDao.deleteById(id)) {
            throw ApiException.notFound("Reservation not found");
        }
    }

    private void validateWithinOpeningHours(LocalTime requestedTime, Restaurant restaurant) {
        LocalTime opening = ValidationUtil.parseTime(restaurant.getOpeningTime(), "Opening time");
        LocalTime closing = ValidationUtil.parseTime(restaurant.getClosingTime(), "Closing time");

        boolean valid;
        if (opening.isBefore(closing)) {
            valid = !requestedTime.isBefore(opening) && !requestedTime.isAfter(closing);
        } else {
            // Supports overnight restaurants (e.g., 18:00 to 02:00)
            valid = !requestedTime.isBefore(opening) || !requestedTime.isAfter(closing);
        }
        if (!valid) {
            throw ApiException.badRequest(
                    "Reservation time must be within restaurant operating hours ("
                            + restaurant.getOpeningTime() + " - " + restaurant.getClosingTime() + ")"
            );
        }
    }
}
