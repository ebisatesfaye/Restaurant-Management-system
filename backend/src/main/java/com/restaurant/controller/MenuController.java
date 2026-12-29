package com.restaurant.controller;

import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.service.MenuService;
import com.restaurant.util.ApiException;
import com.restaurant.util.HttpUtil;
import com.restaurant.util.JsonUtil;
import com.restaurant.util.ValidationUtil;
import com.sun.net.httpserver.HttpExchange;

/**
 * REST endpoints for menu categories (/api/categories/*) and menu items (/api/menu-items/*).
 */
public class MenuController extends BaseController {

    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    public void handleListCategoriesByRestaurant(HttpExchange exchange, int restaurantId) throws Exception {
        HttpUtil.sendJson(exchange, 200, menuService.listCategoriesByRestaurant(restaurantId));
    }

    public void handleGetFullMenu(HttpExchange exchange, int restaurantId) throws Exception {
        HttpUtil.sendJson(exchange, 200, menuService.getFullMenu(restaurantId));
    }

    @Override
    protected void route(HttpExchange exchange, String method, String path) throws Exception {
        if (path.startsWith("/api/categories")) {
            routeCategories(exchange, method, path);
            return;
        }
        if (path.startsWith("/api/menu-items")) {
            routeMenuItems(exchange, method, path);
            return;
        }
        throw ApiException.notFound("Menu endpoint not found");
    }

    private void routeCategories(HttpExchange exchange, String method, String path) throws Exception {
        if ("/api/categories".equals(path)) {
            if ("POST".equals(method)) {
                HttpUtil.requireRole(exchange, "ADMIN", "MANAGER");
                MenuCategory input = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), MenuCategory.class);
                HttpUtil.sendJson(exchange, 201, menuService.createCategory(input));
                return;
            }
            methodNotAllowed(exchange);
            return;
        }

        String prefix = "/api/categories/";
        if (path.startsWith(prefix)) {
            String[] segments = path.substring(prefix.length()).split("/");
            if (segments.length == 1) {
                int categoryId = ValidationUtil.parsePositiveInt(segments[0], "Category ID");
                if ("GET".equals(method)) {
                    HttpUtil.sendJson(exchange, 200, menuService.getCategoryById(categoryId));
                    return;
                }
                if ("PUT".equals(method)) {
                    HttpUtil.requireRole(exchange, "ADMIN", "MANAGER");
                    MenuCategory input = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), MenuCategory.class);
                    HttpUtil.sendJson(exchange, 200, menuService.updateCategory(categoryId, input));
                    return;
                }
                if ("DELETE".equals(method)) {
                    HttpUtil.requireRole(exchange, "ADMIN", "MANAGER");
                    menuService.deleteCategory(categoryId);
                    HttpUtil.sendMessage(exchange, 200, "Menu category deleted successfully");
                    return;
                }
                methodNotAllowed(exchange);
                return;
            }

            if (segments.length == 2 && "items".equals(segments[1])) {
                int categoryId = ValidationUtil.parsePositiveInt(segments[0], "Category ID");
                if ("GET".equals(method)) {
                    HttpUtil.sendJson(exchange, 200, menuService.listItemsByCategory(categoryId));
                    return;
                }
                methodNotAllowed(exchange);
                return;
            }
        }

        throw ApiException.notFound("Category endpoint not found");
    }

    private void routeMenuItems(HttpExchange exchange, String method, String path) throws Exception {
        if ("/api/menu-items".equals(path)) {
            if ("POST".equals(method)) {
                HttpUtil.requireRole(exchange, "ADMIN", "MANAGER");
                MenuItem input = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), MenuItem.class);
                HttpUtil.sendJson(exchange, 201, menuService.createItem(input));
                return;
            }
            methodNotAllowed(exchange);
            return;
        }

        String prefix = "/api/menu-items/";
        if (path.startsWith(prefix)) {
            String[] segments = path.substring(prefix.length()).split("/");
            if (segments.length == 1) {
                int itemId = ValidationUtil.parsePositiveInt(segments[0], "Menu item ID");
                if ("GET".equals(method)) {
                    HttpUtil.sendJson(exchange, 200, menuService.getItemById(itemId));
                    return;
                }
                if ("PUT".equals(method)) {
                    HttpUtil.requireRole(exchange, "ADMIN", "MANAGER");
                    MenuItem input = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), MenuItem.class);
                    HttpUtil.sendJson(exchange, 200, menuService.updateItem(itemId, input));
                    return;
                }
                if ("DELETE".equals(method)) {
                    HttpUtil.requireRole(exchange, "ADMIN", "MANAGER");
                    menuService.deleteItem(itemId);
                    HttpUtil.sendMessage(exchange, 200, "Menu item deleted successfully");
                    return;
                }
                methodNotAllowed(exchange);
                return;
            }

            if (segments.length == 2 && "availability".equals(segments[1])) {
                int itemId = ValidationUtil.parsePositiveInt(segments[0], "Menu item ID");
                if ("PATCH".equals(method) || "PUT".equals(method)) {
                    HttpUtil.requireRole(exchange, "ADMIN", "MANAGER");
                    AvailabilityRequest req = JsonUtil.fromJson(HttpUtil.readRequestBody(exchange), AvailabilityRequest.class);
                    HttpUtil.sendJson(exchange, 200, menuService.updateItemAvailability(itemId, req.availability));
                    return;
                }
                methodNotAllowed(exchange);
                return;
            }
        }

        throw ApiException.notFound("Menu item endpoint not found");
    }

    private static class AvailabilityRequest {
        Boolean availability;
    }
}
