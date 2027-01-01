package com.restaurant;

import com.restaurant.config.DatabaseConfig;
import com.restaurant.config.EnvConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EnvConfigTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void restoreEnvFile() {
        System.clearProperty("env.file");
        System.clearProperty("db.url");
        System.clearProperty("server.port");
        EnvConfig.reloadNow();
    }

    @Test
    void parsesQuotesCommentsExportsAndSpecialPasswordCharacters() {
        Map<String, String> parsed = EnvConfig.parseLines(List.of(
                "# Header comment",
                "",
                "DB_URL=jdbc:mysql://localhost:3306/restaurant_management?useSSL=false&serverTimezone=UTC",
                "export DB_USER='restaurant_user'",
                "DB_PASSWORD=\"pass#123=withQuotes\\\"\"",
                "UNQUOTED_PASS=abc#456",
                "SERVER_PORT=8090 # inline comment"
        ));

        assertEquals(
                "jdbc:mysql://localhost:3306/restaurant_management?useSSL=false&serverTimezone=UTC",
                parsed.get("DB_URL")
        );
        assertEquals("restaurant_user", parsed.get("DB_USER"));
        assertEquals("pass#123=withQuotes\"", parsed.get("DB_PASSWORD"));
        assertEquals("abc#456", parsed.get("UNQUOTED_PASS"));
        assertEquals("8090", parsed.get("SERVER_PORT"));
    }

    @Test
    void monitorsSingleEnvFileAndReloadsChanges() throws Exception {
        Path envFile = tempDir.resolve(".env");
        Files.writeString(envFile, String.join("\n",
                "DB_URL=jdbc:mysql://user1:secret1@db.example.com:4000/restaurant_management",
                "SERVER_PORT=9090",
                "SERVER_THREADS=24",
                "APP_TIMEZONE=UTC",
                "CORS_ALLOWED_ORIGIN=https://app.example.com",
                "TOKEN_TTL_HOURS=12"
        ), StandardCharsets.UTF_8);

        System.setProperty("env.file", envFile.toString());
        EnvConfig.reloadNow();

        assertEquals(9090, DatabaseConfig.getServerPort());
        assertEquals(24, DatabaseConfig.getServerThreads());
        assertEquals(ZoneId.of("UTC"), DatabaseConfig.getAppZoneId());
        assertEquals("https://app.example.com", EnvConfig.get("CORS_ALLOWED_ORIGIN", "cors.allowed.origin", "*"));
        assertEquals(12, EnvConfig.getInt("TOKEN_TTL_HOURS", "token.ttl.hours", 24, 1, 720));
        assertEquals("jdbc:mysql://***:***@db.example.com:4000/restaurant_management",
                DatabaseConfig.getMaskedDatabaseTarget());

        // Modify the .env file and verify reload picks up updated values
        Files.writeString(envFile, String.join("\n",
                "DB_URL=jdbc:mysql://localhost:3306/restaurant_management",
                "SERVER_PORT=9095",
                "SERVER_THREADS=32",
                "APP_TIMEZONE=Africa/Addis_Ababa",
                "CORS_ALLOWED_ORIGIN=*",
                "TOKEN_TTL_HOURS=48"
        ), StandardCharsets.UTF_8);

        EnvConfig.reloadNow();

        assertEquals(9095, DatabaseConfig.getServerPort());
        assertEquals(32, DatabaseConfig.getServerThreads());
        assertEquals(ZoneId.of("Africa/Addis_Ababa"), DatabaseConfig.getAppZoneId());
        assertEquals("*", EnvConfig.get("CORS_ALLOWED_ORIGIN", "cors.allowed.origin", "*"));
        assertEquals(48, EnvConfig.getInt("TOKEN_TTL_HOURS", "token.ttl.hours", 24, 1, 720));
        assertEquals("jdbc:mysql://localhost:3306/restaurant_management",
                DatabaseConfig.getMaskedDatabaseTarget());
    }
}
