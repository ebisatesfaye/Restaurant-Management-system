package com.restaurant.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads and monitors a single backend .env file for configuration changes at runtime.
 * Resolution precedence: OS environment variable > JVM system property > .env file > fallback.
 */
public final class EnvConfig {

    private static final long RELOAD_CHECK_INTERVAL_MS = 2000L;
    private static final Object RELOAD_LOCK = new Object();

    private static volatile Path activeEnvFile;
    private static volatile FileTime lastModifiedTime;
    private static volatile long lastFileSize = -1L;
    private static volatile long lastCheckedMs = 0L;
    private static volatile Map<String, String> envValues = Collections.emptyMap();
    private static volatile boolean initialLoadLogged = false;

    static {
        reloadNow();
    }

    private EnvConfig() {
    }

    public static String get(String envKey, String sysPropKey, String fallback) {
        String osEnv = System.getenv(envKey);
        if (osEnv != null && !osEnv.isBlank()) {
            return osEnv.trim();
        }
        if (sysPropKey != null && !sysPropKey.isBlank()) {
            String sysProp = System.getProperty(sysPropKey);
            if (sysProp != null && !sysProp.isBlank()) {
                return sysProp.trim();
            }
        }
        reloadIfStale();
        String fileVal = envValues.get(envKey);
        if (fileVal != null && !fileVal.isBlank()) {
            return fileVal.trim();
        }
        return fallback;
    }

    public static String getFirstNonBlank(String[] envKeys, String[] sysPropKeys, String fallback) {
        for (int i = 0; i < envKeys.length; i++) {
            String sysKey = (sysPropKeys != null && i < sysPropKeys.length) ? sysPropKeys[i] : null;
            String val = get(envKeys[i], sysKey, null);
            if (val != null && !val.isBlank()) {
                return val;
            }
        }
        return fallback;
    }

    public static int getInt(String envKey, String sysPropKey, int fallback, int min, int max) {
        String raw = get(envKey, sysPropKey, null);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            return (parsed >= min && parsed <= max) ? parsed : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static String getActiveEnvFileDisplay() {
        reloadIfStale();
        Path path = activeEnvFile;
        return path != null ? path.toAbsolutePath().normalize().toString() : "none (using OS env/defaults)";
    }

    public static void reloadIfStale() {
        long now = System.currentTimeMillis();
        if (now - lastCheckedMs < RELOAD_CHECK_INTERVAL_MS) {
            return;
        }
        reloadNow();
    }

    public static void reloadNow() {
        synchronized (RELOAD_LOCK) {
            lastCheckedMs = System.currentTimeMillis();
            Path resolved = resolveEnvFilePath();
            if (resolved == null || !Files.isRegularFile(resolved)) {
                if (activeEnvFile != null) {
                    activeEnvFile = null;
                    lastModifiedTime = null;
                    lastFileSize = -1L;
                    envValues = Collections.emptyMap();
                    System.err.println("Warning: .env file removed; using OS environment variables/defaults.");
                }
                return;
            }

            try {
                FileTime currentMtime = Files.getLastModifiedTime(resolved);
                long currentSize = Files.size(resolved);
                boolean sameFile = resolved.equals(activeEnvFile);
                if (sameFile && currentMtime.equals(lastModifiedTime) && currentSize == lastFileSize) {
                    return;
                }

                Map<String, String> parsed = loadFromPath(resolved);
                boolean isReload = initialLoadLogged && activeEnvFile != null;
                activeEnvFile = resolved;
                lastModifiedTime = currentMtime;
                lastFileSize = currentSize;
                envValues = parsed;
                if (isReload) {
                    System.out.println("Reloaded updated environment config from: "
                            + resolved.toAbsolutePath().normalize());
                }
                initialLoadLogged = true;
            } catch (IOException e) {
                System.err.println("Warning: Could not read .env file (" + resolved + "): " + e.getMessage());
            }
        }
    }

    public static Map<String, String> loadFromPath(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        return parseLines(lines);
    }

    public static Map<String, String> parseLines(List<String> lines) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String rawLine : lines) {
            if (rawLine == null) {
                continue;
            }
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("export ") || line.startsWith("export\t")) {
                line = line.substring(6).trim();
            }
            int eqIndex = line.indexOf('=');
            if (eqIndex <= 0) {
                continue;
            }
            String key = line.substring(0, eqIndex).trim();
            if (key.isEmpty()) {
                continue;
            }
            String rawValue = line.substring(eqIndex + 1).trim();
            map.put(key, normalizeValue(rawValue));
        }
        return Collections.unmodifiableMap(map);
    }

    private static String normalizeValue(String rawValue) {
        if (rawValue.length() >= 2 && rawValue.startsWith("\"") && rawValue.endsWith("\"")) {
            String inner = rawValue.substring(1, rawValue.length() - 1);
            return inner
                    .replace("\\n", "\n")
                    .replace("\\r", "\r")
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\");
        }
        if (rawValue.length() >= 2 && rawValue.startsWith("'") && rawValue.endsWith("'")) {
            return rawValue.substring(1, rawValue.length() - 1);
        }
        int commentIdx = findInlineCommentIndex(rawValue);
        if (commentIdx >= 0) {
            return rawValue.substring(0, commentIdx).trim();
        }
        return rawValue;
    }

    private static int findInlineCommentIndex(String value) {
        for (int i = 1; i < value.length(); i++) {
            if (value.charAt(i) == '#' && Character.isWhitespace(value.charAt(i - 1))) {
                return i;
            }
        }
        return -1;
    }

    private static Path resolveEnvFilePath() {
        String explicit = System.getProperty("env.file");
        if (explicit == null || explicit.isBlank()) {
            explicit = System.getenv("ENV_FILE");
        }
        if (explicit != null && !explicit.isBlank()) {
            return Path.of(explicit.trim());
        }

        List<Path> candidates = List.of(
                Path.of("backend", ".env"),
                Path.of(".env"),
                Path.of("..", ".env")
        );
        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }
}
