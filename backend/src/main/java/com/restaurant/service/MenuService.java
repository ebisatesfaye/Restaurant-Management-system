package com.restaurant.service;

import com.restaurant.dao.MenuCategoryDao;
import com.restaurant.dao.MenuItemDao;
import com.restaurant.dao.RestaurantDao;
import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Restaurant;
import com.restaurant.util.ApiException;
import com.restaurant.util.ValidationUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Business logic and validation for menu categories and menu items.
 */
public class MenuService {

    private final MenuCategoryDao categoryDao;
    private final MenuItemDao itemDao;
    private final RestaurantDao restaurantDao;

    public MenuService(MenuCategoryDao categoryDao, MenuItemDao itemDao, RestaurantDao restaurantDao) {
        this.categoryDao = categoryDao;
        this.itemDao = itemDao;
        this.restaurantDao = restaurantDao;
    }

    public List<MenuCategory> listCategoriesByRestaurant(int restaurantId) throws SQLException {
        if (!restaurantDao.existsById(restaurantId)) {
            throw ApiException.notFound("Restaurant not found");
        }
        return categoryDao.findByRestaurantId(restaurantId);
    }

    public MenuCategory getCategoryById(int id) throws SQLException {
        return categoryDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Menu category not found"));
    }

    /**
     * Returns a restaurant's full menu grouped by category in 2 queries (no N+1).
     */
    public Map<String, Object> getFullMenu(int restaurantId) throws SQLException {
        Restaurant restaurant = restaurantDao.findById(restaurantId)
                .orElseThrow(() -> ApiException.notFound("Restaurant not found"));
        List<MenuCategory> categories = categoryDao.findByRestaurantId(restaurantId);
        List<MenuItem> allItems = itemDao.findByRestaurantId(restaurantId);

        Map<Integer, List<MenuItem>> itemsByCategory = new LinkedHashMap<>();
        for (MenuCategory cat : categories) {
            itemsByCategory.put(cat.getId(), new ArrayList<>());
        }
        for (MenuItem item : allItems) {
            itemsByCategory.computeIfAbsent(item.getCategoryId(), k -> new ArrayList<>()).add(item);
        }

        List<Map<String, Object>> grouped = new ArrayList<>();
        for (MenuCategory cat : categories) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", cat.getId());
            entry.put("restaurantId", cat.getRestaurantId());
            entry.put("name", cat.getName());
            entry.put("description", cat.getDescription());
            entry.put("items", itemsByCategory.getOrDefault(cat.getId(), List.of()));
            grouped.add(entry);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("restaurantId", restaurant.getId());
        result.put("restaurantName", restaurant.getName());
        result.put("categories", grouped);
        result.put("items", allItems);
        return result;
    }

    public MenuCategory createCategory(MenuCategory input) throws SQLException {
        if (input == null || input.getRestaurantId() == null || input.getRestaurantId() <= 0) {
            throw ApiException.badRequest("Valid restaurantId is required");
        }
        if (!restaurantDao.existsById(input.getRestaurantId())) {
            throw ApiException.notFound("Restaurant not found");
        }
        String name = ValidationUtil.requireNonBlank(input.getName(), "Category name", 100);
        String description = ValidationUtil.optionalText(input.getDescription(), "Description", 1000);

        if (categoryDao.existsByRestaurantAndName(input.getRestaurantId(), name, null)) {
            throw ApiException.badRequest("A category with this name already exists for the restaurant");
        }

        MenuCategory category = new MenuCategory();
        category.setRestaurantId(input.getRestaurantId());
        category.setName(name);
        category.setDescription(description);
        return categoryDao.create(category);
    }

    public MenuCategory updateCategory(int id, MenuCategory input) throws SQLException {
        MenuCategory existing = categoryDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Menu category not found"));
        if (input == null) {
            throw ApiException.badRequest("Category data is required");
        }

        int restaurantId = (input.getRestaurantId() != null && input.getRestaurantId() > 0)
                ? input.getRestaurantId()
                : existing.getRestaurantId();
        if (!restaurantDao.existsById(restaurantId)) {
            throw ApiException.notFound("Restaurant not found");
        }

        String name = ValidationUtil.requireNonBlank(input.getName(), "Category name", 100);
        String description = ValidationUtil.optionalText(input.getDescription(), "Description", 1000);

        if (categoryDao.existsByRestaurantAndName(restaurantId, name, id)) {
            throw ApiException.badRequest("A category with this name already exists for the restaurant");
        }

        MenuCategory updated = new MenuCategory();
        updated.setId(id);
        updated.setRestaurantId(restaurantId);
        updated.setName(name);
        updated.setDescription(description);
        categoryDao.update(updated);

        return categoryDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Menu category not found"));
    }

    public void deleteCategory(int id) throws SQLException {
        if (!categoryDao.deleteById(id)) {
            throw ApiException.notFound("Menu category not found");
        }
    }

    public List<MenuItem> listItemsByCategory(int categoryId) throws SQLException {
        categoryDao.findById(categoryId)
                .orElseThrow(() -> ApiException.notFound("Menu category not found"));
        return itemDao.findByCategoryId(categoryId);
    }

    public MenuItem getItemById(int id) throws SQLException {
        return itemDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Menu item not found"));
    }

    public MenuItem createItem(MenuItem input) throws SQLException {
        if (input == null || input.getCategoryId() == null || input.getCategoryId() <= 0) {
            throw ApiException.badRequest("Valid categoryId is required");
        }
        categoryDao.findById(input.getCategoryId())
                .orElseThrow(() -> ApiException.notFound("Menu category not found"));

        String name = ValidationUtil.requireNonBlank(input.getName(), "Menu item name", 120);
        String description = ValidationUtil.optionalText(input.getDescription(), "Description", 1000);
        BigDecimal price = ValidationUtil.requirePositivePrice(input.getPrice(), "Price")
                .setScale(2, RoundingMode.HALF_UP);
        boolean available = input.getAvailability() == null || input.getAvailability();

        MenuItem item = new MenuItem();
        item.setCategoryId(input.getCategoryId());
        item.setName(name);
        item.setDescription(description);
        item.setPrice(price);
        item.setAvailability(available);
        return itemDao.create(item);
    }

    public MenuItem updateItem(int id, MenuItem input) throws SQLException {
        MenuItem existing = itemDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Menu item not found"));
        if (input == null) {
            throw ApiException.badRequest("Menu item data is required");
        }

        int categoryId = (input.getCategoryId() != null && input.getCategoryId() > 0)
                ? input.getCategoryId()
                : existing.getCategoryId();
        if (categoryId != existing.getCategoryId()) {
            categoryDao.findById(categoryId)
                    .orElseThrow(() -> ApiException.notFound("Menu category not found"));
        }

        String name = ValidationUtil.requireNonBlank(input.getName(), "Menu item name", 120);
        String description = ValidationUtil.optionalText(input.getDescription(), "Description", 1000);
        BigDecimal price = ValidationUtil.requirePositivePrice(input.getPrice(), "Price")
                .setScale(2, RoundingMode.HALF_UP);
        boolean available = input.getAvailability() != null ? input.getAvailability() : existing.getAvailability();

        MenuItem updated = new MenuItem();
        updated.setId(id);
        updated.setCategoryId(categoryId);
        updated.setName(name);
        updated.setDescription(description);
        updated.setPrice(price);
        updated.setAvailability(available);
        itemDao.update(updated);

        return itemDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Menu item not found"));
    }

    public MenuItem updateItemAvailability(int id, Boolean availability) throws SQLException {
        if (availability == null) {
            throw ApiException.badRequest("availability (true/false) is required");
        }
        if (!itemDao.updateAvailability(id, availability)) {
            throw ApiException.notFound("Menu item not found");
        }
        return itemDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("Menu item not found"));
    }

    public void deleteItem(int id) throws SQLException {
        if (!itemDao.deleteById(id)) {
            throw ApiException.notFound("Menu item not found");
        }
    }
}
