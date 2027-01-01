package com.restaurant.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.ZoneId;

/**
 * Provides JDBC connections and runtime settings monitored from the backend .env file.
 */
public final class DatabaseConfig {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/restaurant_management?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "restaurant_user";
    private static final String DEFAULT_PASSWORD = "";
    private static final int DEFAULT_PORT = 8080;

    private DatabaseConfig() {
    }

    public static Connection getConnection() throws SQLException {
        String url = resolveJdbcUrl();
        String user = EnvConfig.get("DB_USER", "db.user", null);
        String password = EnvConfig.get("DB_PASSWORD", "db.password", null);

        if ((user == null || user.isBlank()) && hasEmbeddedCredentials(url)) {
            return DriverManager.getConnection(url);
        }
        String resolvedUser = (user != null && !user.isBlank()) ? user : DEFAULT_USER;
        String resolvedPassword = password != null ? password : DEFAULT_PASSWORD;
        return DriverManager.getConnection(url, resolvedUser, resolvedPassword);
    }

    public static int getServerPort() {
        return EnvConfig.getInt("SERVER_PORT", "server.port", DEFAULT_PORT, 1, 65535);
    }

    public static int getServerThreads() {
        return EnvConfig.getInt("SERVER_THREADS", "server.threads", 16, 1, 256);
    }

    public static ZoneId getAppZoneId() {
        String raw = EnvConfig.get("APP_TIMEZONE", "app.timezone", "");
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

    /**
     * Returns the database JDBC URL with any embedded user:password masked for safe logging.
     */
    public static String getMaskedDatabaseTarget() {
        String url = resolveJdbcUrl();
        int schemeEnd = url.indexOf("://");
        if (schemeEnd < 0) {
            return url;
        }
        int atIdx = url.indexOf('@', schemeEnd + 3);
        int slashIdx = url.indexOf('/', schemeEnd + 3);
        if (atIdx > schemeEnd && (slashIdx < 0 || atIdx < slashIdx)) {
            return url.substring(0, schemeEnd + 3) + "***:***@" + url.substring(atIdx + 1);
        }
        return url;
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

    private static String resolveJdbcUrl() {
        String rawUrl = EnvConfig.getFirstNonBlank(
                new String[]{"DB_URL", "DATABASE_URL"},
                new String[]{"db.url", "database.url"},
                DEFAULT_URL
        );
        if (rawUrl.startsWith("mysql://")) {
            return "jdbc:" + rawUrl;
        }
        return rawUrl;
    }

    private static boolean hasEmbeddedCredentials(String url) {
        int schemeEnd = url.indexOf("://");
        if (schemeEnd < 0) {
            return false;
        }
        int atIdx = url.indexOf('@', schemeEnd + 3);
        int slashIdx = url.indexOf('/', schemeEnd + 3);
        return atIdx > schemeEnd && (slashIdx < 0 || atIdx < slashIdx);
    }
}
