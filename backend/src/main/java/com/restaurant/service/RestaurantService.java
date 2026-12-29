package com.restaurant.service;

import com.restaurant.dao.RestaurantDao;
import com.restaurant.model.Restaurant;
import com.restaurant.util.ApiException;
import com.restaurant.util.ValidationUtil;

import java.sql.SQLException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Business logic and validation for restaurant CRUD operations.
 */
public class RestaurantService {

    private static final DateTimeFormatter SQL_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final RestaurantDao restaurantDao;

    public RestaurantService(RestaurantDao restaurantDao) {
        this.restaurantDao = restaurantDao;
    }

    public List<Restaurant> listAll(String search) throws SQLException {
        return listAll(search, null, null);
    }

    public List<Restaurant> listAll(String search, Integer limit, Integer offset) throws SQLException {
        return restaurantDao.findAll(search, limit, offset);
    }

    public Restaurant getById(int id) throws SQLException {
        return restaurantDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Restaurant not found"));
    }

    public Restaurant create(Restaurant input) throws SQLException {
        Restaurant sanitized = validateAndNormalize(input);
        return restaurantDao.create(sanitized);
    }

    public Restaurant update(int id, Restaurant input) throws SQLException {
        if (!restaurantDao.existsById(id)) {
            throw ApiException.notFound("Restaurant not found");
        }
        Restaurant sanitized = validateAndNormalize(input);
        sanitized.setId(id);
        restaurantDao.update(sanitized);
        return getById(id);
    }

    public void delete(int id) throws SQLException {
        if (!restaurantDao.deleteById(id)) {
            throw ApiException.notFound("Restaurant not found");
        }
    }

    private Restaurant validateAndNormalize(Restaurant input) {
        if (input == null) {
            throw ApiException.badRequest("Restaurant data is required");
        }
        String name = ValidationUtil.requireNonBlank(input.getName(), "Restaurant name", 150);
        String description = ValidationUtil.optionalText(input.getDescription(), "Description", 2000);
        String address = ValidationUtil.requireNonBlank(input.getAddress(), "Address", 255);
        String phone = ValidationUtil.validatePhone(input.getPhone());
        LocalTime open = ValidationUtil.parseTime(input.getOpeningTime(), "Opening time");
        LocalTime close = ValidationUtil.parseTime(input.getClosingTime(), "Closing time");

        if (open.equals(close)) {
            throw ApiException.badRequest("Opening time and closing time cannot be identical");
        }

        Restaurant sanitized = new Restaurant();
        sanitized.setName(name);
        sanitized.setDescription(description);
        sanitized.setAddress(address);
        sanitized.setPhone(phone);
        sanitized.setOpeningTime(open.format(SQL_TIME_FORMAT));
        sanitized.setClosingTime(close.format(SQL_TIME_FORMAT));
        return sanitized;
    }
}
