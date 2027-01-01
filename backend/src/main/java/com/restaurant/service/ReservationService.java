package com.restaurant.service;

import com.restaurant.config.DatabaseConfig;
import com.restaurant.dao.ReservationDao;
import com.restaurant.dao.RestaurantDao;
import com.restaurant.model.Reservation;
import com.restaurant.model.Restaurant;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.ValidationUtil;

import java.sql.SQLException;
import java.time.Clock;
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
    private final Clock fixedClock;

    public ReservationService(ReservationDao reservationDao, RestaurantDao restaurantDao) {
        this(reservationDao, restaurantDao, null);
    }

    public ReservationService(ReservationDao reservationDao, RestaurantDao restaurantDao, Clock clock) {
        this.reservationDao = reservationDao;
        this.restaurantDao = restaurantDao;
        this.fixedClock = clock;
    }

    private Clock currentClock() {
        return fixedClock != null ? fixedClock : Clock.system(DatabaseConfig.getAppZoneId());
    }

    public Reservation create(Reservation input, AuthContext actor) throws SQLException {
        if (input == null || input.getRestaurantId() == null || input.getRestaurantId() <= 0) {
            throw ApiException.badRequest("Valid restaurantId is required");
        }
        Restaurant restaurant = restaurantDao.findById(input.getRestaurantId())
                .orElseThrow(() -> ApiException.notFound("Restaurant not found"));

        Clock activeClock = currentClock();
        LocalDate date = ValidationUtil.parseDate(input.getReservationDate(), "Reservation date");
        LocalDate today = LocalDate.now(activeClock);
        if (date.isBefore(today)) {
            throw ApiException.badRequest("Reservation date cannot be in the past");
        }

        LocalTime time = ValidationUtil.parseTime(input.getReservationTime(), "Reservation time");
        if (date.equals(today) && time.isBefore(LocalTime.now(activeClock))) {
            throw ApiException.badRequest("Reservation time cannot be in the past");
        }

        validateWithinOpeningHours(time, restaurant);

        int guests = ValidationUtil.requireRange(input.getNumberOfGuests(), 1, 50, "Number of guests");
        String sqlTime = time.format(SQL_TIME_FORMAT);

        if (reservationDao.existsActiveDuplicate(actor.getUserId(), restaurant.getId(), date.toString(), sqlTime)) {
            throw ApiException.conflict("You already have an active reservation at this restaurant for that date and time");
        }

        Reservation reservation = new Reservation();
        reservation.setUserId(actor.getUserId());
        reservation.setRestaurantId(restaurant.getId());
        reservation.setReservationDate(date.toString());
        reservation.setReservationTime(sqlTime);
        reservation.setNumberOfGuests(guests);
        reservation.setStatus("PENDING");

        return reservationDao.create(reservation);
    }

    public List<Reservation> list(AuthContext actor, String statusFilter, Integer restaurantIdFilter) throws SQLException {
        return list(actor, statusFilter, restaurantIdFilter, null, null);
    }

    public List<Reservation> list(
            AuthContext actor,
            String statusFilter,
            Integer restaurantIdFilter,
            Integer limit,
            Integer offset) throws SQLException {
        String normalizedStatus = null;
        if (statusFilter != null && !statusFilter.isBlank()) {
            normalizedStatus = ValidationUtil.validateReservationStatus(statusFilter);
        }
        Integer userIdFilter = actor.hasRole("ADMIN", "MANAGER") ? null : actor.getUserId();
        return reservationDao.findAll(userIdFilter, normalizedStatus, restaurantIdFilter, limit, offset);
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
        String currentStatus = existing.getStatus();

        boolean isStaff = actor.hasRole("ADMIN", "MANAGER");
        if (!isStaff) {
            if (existing.getUserId() != actor.getUserId()) {
                throw ApiException.forbidden("You can only modify your own reservations");
            }
            if (!"CANCELLED".equals(targetStatus)) {
                throw ApiException.forbidden("Customers can only cancel reservations");
            }
            if (isPastReservation(existing)) {
                throw ApiException.badRequest("Past reservations cannot be cancelled");
            }
        }

        if ("CANCELLED".equals(currentStatus)) {
            if ("CANCELLED".equals(targetStatus)) {
                throw ApiException.badRequest("Reservation is already cancelled");
            }
            throw ApiException.badRequest("Cancelled reservations cannot be reopened");
        }
        if ("CONFIRMED".equals(currentStatus) && "PENDING".equals(targetStatus)) {
            throw ApiException.badRequest("Confirmed reservations cannot be reverted to PENDING");
        }
        if (currentStatus.equals(targetStatus)) {
            return existing;
        }

        reservationDao.updateStatus(id, targetStatus);
        return reservationDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Reservation not found"));
    }


    private boolean isPastReservation(Reservation reservation) {
    Clock activeClock = currentClock();

    LocalDate date = ValidationUtil.parseDate(
            reservation.getReservationDate(), "Reservation date");

    LocalDate today = LocalDate.now(activeClock);

    if (date.isBefore(today)) {
        return true;
    }

    if (date.equals(today)) {
        LocalTime time = ValidationUtil.parseTime(
                reservation.getReservationTime(), "Reservation time");

        return time.isBefore(LocalTime.now(activeClock));
    }

    return false;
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
