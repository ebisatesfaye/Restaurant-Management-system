package com.restaurant.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;

/**
 * Shared Gson serialization and deserialization helpers.
 */
public final class JsonUtil {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .create();

    private JsonUtil() {
    }

    public static String toJson(Object value) {
        return GSON.toJson(value);
    }

    public static <T> T fromJson(String json, Class<T> clazz) {
        if (json == null || json.isBlank()) {
            throw ApiException.badRequest("Request body must not be empty");
        }
        try {
            T parsed = GSON.fromJson(json, clazz);
            if (parsed == null) {
                throw ApiException.badRequest("Invalid JSON request body");
            }
            return parsed;
        } catch (JsonSyntaxException e) {
            throw ApiException.badRequest("Invalid JSON format");
        }
    }
}
