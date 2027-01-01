package com.restaurant;

import com.restaurant.config.DatabaseConfig;
import com.restaurant.config.EnvConfig;
import com.restaurant.config.SchemaMigrator;
import com.restaurant.controller.AuthController;
import com.restaurant.controller.BaseController;
import com.restaurant.controller.MenuController;
import com.restaurant.controller.ReservationController;
import com.restaurant.controller.RestaurantController;
import com.restaurant.controller.ReviewController;
import com.restaurant.controller.StatisticsController;
import com.restaurant.controller.SwaggerController;
import com.restaurant.controller.UserController;
import com.restaurant.dao.MenuCategoryDao;
import com.restaurant.dao.MenuItemDao;
import com.restaurant.dao.ReservationDao;
import com.restaurant.dao.RestaurantDao;
import com.restaurant.dao.ReviewDao;
import com.restaurant.dao.StatisticsDao;
import com.restaurant.dao.UserDao;
import com.restaurant.service.AuthService;
import com.restaurant.service.MenuService;
import com.restaurant.service.ReservationService;
import com.restaurant.service.RestaurantService;
import com.restaurant.service.ReviewService;
import com.restaurant.service.StatisticsService;
import com.restaurant.service.UserService;
import com.restaurant.util.ApiException;
import com.restaurant.util.HttpUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Application entrypoint for the Restaurant Management System REST API server.
 */
public class Main {

    public static void main(String[] args) throws IOException {
        // int port = DatabaseConfig.getServerPort();
        int port = Integer.parseInt(
        System.getenv().getOrDefault("PORT", "8080")
);

        // Initialize DAOs
        UserDao userDao = new UserDao();
        RestaurantDao restaurantDao = new RestaurantDao();
        MenuCategoryDao categoryDao = new MenuCategoryDao();
        MenuItemDao itemDao = new MenuItemDao();
        ReservationDao reservationDao = new ReservationDao();
        ReviewDao reviewDao = new ReviewDao();
        StatisticsDao statisticsDao = new StatisticsDao();

        // Initialize Services
        AuthService authService = new AuthService(userDao);
        UserService userService = new UserService(userDao);
        RestaurantService restaurantService = new RestaurantService(restaurantDao);
        MenuService menuService = new MenuService(categoryDao, itemDao, restaurantDao);
        ReservationService reservationService = new ReservationService(reservationDao, restaurantDao);
        ReviewService reviewService = new ReviewService(reviewDao, restaurantDao);
        StatisticsService statisticsService = new StatisticsService(statisticsDao);

        // Initialize Controllers
        AuthController authController = new AuthController(authService);
        UserController userController = new UserController(userService);
        MenuController menuController = new MenuController(menuService);
        ReviewController reviewController = new ReviewController(reviewService);
        RestaurantController restaurantController =
                new RestaurantController(restaurantService, menuController, reviewController);
        ReservationController reservationController = new ReservationController(reservationService);
        StatisticsController statisticsController = new StatisticsController(statisticsService);
        SwaggerController swaggerController = new SwaggerController();

        // HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        HttpServer server = HttpServer.create(
        new InetSocketAddress("0.0.0.0", port), 0
);
        server.createContext("/api/auth", authController);
        server.createContext("/api/users", userController);
        server.createContext("/api/restaurants", restaurantController);
        server.createContext("/api/categories", menuController);
        server.createContext("/api/menu-items", menuController);
        server.createContext("/api/reservations", reservationController);
        server.createContext("/api/reviews", reviewController);
        server.createContext("/api/statistics", statisticsController);
        server.createContext("/api/openapi.json", swaggerController);
        server.createContext("/openapi.json", swaggerController);
        server.createContext("/swagger", swaggerController);
        server.createContext("/docs", swaggerController);
        server.createContext("/", new RootHealthController());
        server.setExecutor(Executors.newFixedThreadPool(DatabaseConfig.getServerThreads()));

        boolean dbOk = DatabaseConfig.testConnection();
        if (dbOk) {
            SchemaMigrator.ensureUserProfileColumns();
        }
        System.out.println("====================================================");
        System.out.println(" Restaurant Management System REST API");
        System.out.println(" Env File:     " + EnvConfig.getActiveEnvFileDisplay());
        System.out.println(" DB Target:    " + DatabaseConfig.getMaskedDatabaseTarget());
        System.out.println(" Listening on: http://localhost:" + port);
        System.out.println(" Swagger UI:   http://localhost:" + port + "/swagger");
        System.out.println(" OpenAPI Spec: http://localhost:" + port + "/api/openapi.json");
        System.out.println(" MySQL Status: " + (dbOk ? "CONNECTED" : "DISCONNECTED (check backend/.env and MySQL)"));
        System.out.println("====================================================");

        server.start();
    }

    /**
     * Handles API info/health endpoints and returns clean 404 JSON for unknown routes.
     */
    private static class RootHealthController extends BaseController {

        @Override
        protected void route(HttpExchange exchange, String method, String path) throws Exception {
            if ("/".equals(path) || "/api".equals(path) || "/api/health".equals(path)) {
                if (!"GET".equals(method)) {
                    methodNotAllowed(exchange);
                    return;
                }
                Map<String, Object> info = new LinkedHashMap<>();
                info.put("service", "Restaurant Management System REST API");
                info.put("status", "UP");
                info.put("databaseConnected", DatabaseConfig.testConnection());
                info.put("endpoints", List.of(
                        "/api/auth/register",
                        "/api/auth/login",
                        "/api/auth/logout",
                        "/api/auth/me",
                        "/api/auth/me/summary",
                        "/api/auth/change-email",
                        "/api/auth/change-password",
                        "/api/users",
                        "/api/restaurants",
                        "/api/restaurants/{id}/categories",
                        "/api/restaurants/{id}/menu",
                        "/api/categories",
                        "/api/categories/{id}/items",
                        "/api/menu-items",
                        "/api/reservations",
                        "/api/reviews",
                        "/api/restaurants/{id}/reviews",
                        "/api/statistics",
                        "/api/openapi.json",
                        "/swagger"
                ));
                HttpUtil.sendJson(exchange, 200, info);
                return;
            }
            throw ApiException.notFound("Endpoint not found");
        }
    }
}
