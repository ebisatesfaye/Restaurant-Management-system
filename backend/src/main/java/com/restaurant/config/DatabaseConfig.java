package com.restaurant.config;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Properties;

/**
 * Loads database and server settings from config.properties, system properties,
 * or environment variables and provides JDBC connections to MySQL.
 */
public final class DatabaseConfig {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/restaurant_management?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "restaurant_user";
    private static final String DEFAULT_PASSWORD = "1234";
    private static final int DEFAULT_PORT = 8080;

    private static final String url;
    private static final String user;
    private static final String password;
    private static final int serverPort;
    private static final ZoneId appZoneId;

    static {
        Properties props = new Properties();
        try (InputStream in = DatabaseConfig.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            System.err.println("Warning: Could not load config.properties, using defaults.");
        }

        url = resolveSetting("DB_URL", "db.url", props, DEFAULT_URL);
        user = resolveSetting("DB_USER", "db.user", props, DEFAULT_USER);
        password = resolveSetting("DB_PASSWORD", "db.password", props, DEFAULT_PASSWORD);
        serverPort = parsePort(resolveSetting("SERVER_PORT", "server.port", props, String.valueOf(DEFAULT_PORT)));
        appZoneId = parseZoneId(resolveSetting("APP_TIMEZONE", "app.timezone", props, ""));
    }

    private DatabaseConfig() {
    }

    private static String resolveSetting(String envKey, String propKey, Properties props, String fallback) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        String sysVal = System.getProperty(propKey);
        if (sysVal != null && !sysVal.isBlank()) {
            return sysVal.trim();
        }
        String fileVal = props.getProperty(propKey);
        if (fileVal != null && !fileVal.isBlank()) {
            return fileVal.trim();
        }
        return fallback;
    }

    private static int parsePort(String raw) {
        try {
            int port = Integer.parseInt(raw);
            return (port > 0 && port <= 65535) ? port : DEFAULT_PORT;
        } catch (NumberFormatException e) {
            return DEFAULT_PORT;
        }
    }

    private static ZoneId parseZoneId(String raw) {
        if (raw == null || raw.isBlank()) {
            return ZoneId.systemDefault();
        }
        try {
            return ZoneId.of(raw.trim());
        } catch (DateTimeException e) {
            System.err.println("Warning: Invalid APP_TIMEZONE '" + raw + "', falling back to system default.");
            return ZoneId.systemDefault();
        }
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    public static int getServerPort() {
        return serverPort;
    }

    public static ZoneId getAppZoneId() {
        return appZoneId;
    }

    /**
     * Checks connectivity to MySQL on startup without exposing credentials.
     */
    public static boolean testConnection() {
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT 1");
             ResultSet rs = stmt.executeQuery()) {
            return rs.next();
        } catch (SQLException e) {
            System.err.println("Database connection failed (" + e.getSQLState() + "): " + e.getMessage());
            return false;
        }
    }
}
