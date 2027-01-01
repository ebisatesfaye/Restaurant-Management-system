package com.restaurant;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.restaurant.controller.SwaggerController;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit and HTTP tests for OpenAPI 3.0 spec validity and Swagger UI endpoints.
 */
class SwaggerTest {

    @Test
    void openApiSpecCoversAllEndpointsAndResolvesAllRefs() {
        SwaggerController controller = new SwaggerController();
        String json = controller.buildOpenApiJson("http://localhost:8080");
        JsonObject spec = JsonParser.parseString(json).getAsJsonObject();

        assertEquals("3.0.3", spec.get("openapi").getAsString());
        assertEquals("http://localhost:8080",
                spec.getAsJsonArray("servers").get(0).getAsJsonObject().get("url").getAsString());

        JsonObject paths = spec.getAsJsonObject("paths");
        List<String> expectedPaths = List.of(
                "/api/health",
                "/api/auth/register",
                "/api/auth/login",
                "/api/auth/logout",
                "/api/auth/me",
                "/api/auth/me/summary",
                "/api/auth/change-email",
                "/api/auth/change-password",
                "/api/users",
                "/api/users/{id}",
                "/api/restaurants",
                "/api/restaurants/{id}",
                "/api/restaurants/{id}/menu",
                "/api/restaurants/{id}/categories",
                "/api/restaurants/{id}/reviews",
                "/api/categories",
                "/api/categories/{id}",
                "/api/categories/{id}/items",
                "/api/menu-items",
                "/api/menu-items/{id}",
                "/api/menu-items/{id}/availability",
                "/api/reservations",
                "/api/reservations/{id}",
                "/api/reservations/{id}/status",
                "/api/reviews",
                "/api/reviews/{id}",
                "/api/statistics"
        );
        for (String expected : expectedPaths) {
            assertTrue(paths.has(expected), "Missing OpenAPI path: " + expected);
        }

        JsonObject components = spec.getAsJsonObject("components");
        assertTrue(components.getAsJsonObject("securitySchemes").has("bearerAuth"));
        assertAllRefsResolve(spec, spec);
    }

    @Test
    void swaggerHttpEndpointsServeSpecUiAndRedirects() throws Exception {
        SwaggerController controller = new SwaggerController();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/openapi.json", controller);
        server.createContext("/openapi.json", controller);
        server.createContext("/swagger", controller);
        server.createContext("/docs", controller);
        server.start();

        try {
            int port = server.getAddress().getPort();
            String baseUrl = "http://127.0.0.1:" + port;
            HttpClient client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .build();

            HttpResponse<String> specRes = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/api/openapi.json")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, specRes.statusCode());
            assertTrue(specRes.headers().firstValue("Content-Type").orElse("").contains("application/json"));
            assertEquals("*", specRes.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
            JsonObject liveSpec = JsonParser.parseString(specRes.body()).getAsJsonObject();
            assertEquals(baseUrl,
                    liveSpec.getAsJsonArray("servers").get(0).getAsJsonObject().get("url").getAsString());

            HttpResponse<String> headSpecRes = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/api/openapi.json"))
                            .method("HEAD", HttpRequest.BodyPublishers.noBody())
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(specRes.statusCode(), headSpecRes.statusCode());
            assertEquals(specRes.headers().firstValue("Content-Type"),
                    headSpecRes.headers().firstValue("Content-Type"));
            assertEquals(specRes.headers().firstValue("Content-Length"),
                    headSpecRes.headers().firstValue("Content-Length"));
            assertEquals(specRes.headers().firstValue("Access-Control-Allow-Origin"),
                    headSpecRes.headers().firstValue("Access-Control-Allow-Origin"));
            assertTrue(headSpecRes.body().isEmpty());

            HttpResponse<String> uiRes = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/swagger")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, uiRes.statusCode());
            assertTrue(uiRes.headers().firstValue("Content-Type").orElse("").contains("text/html"));
            assertTrue(uiRes.body().contains("/api/openapi.json"));
            assertTrue(uiRes.body().contains("SwaggerUIBundle"));

            HttpResponse<String> docsRes = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/docs")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(302, docsRes.statusCode());
            assertEquals("/swagger", docsRes.headers().firstValue("Location").orElse(""));

            if (controller.isWebJarAvailable()) {
                HttpResponse<String> bundleRes = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + "/swagger/assets/swagger-ui-bundle.js")).GET().build(),
                        HttpResponse.BodyHandlers.ofString()
                );
                assertEquals(200, bundleRes.statusCode());
                assertTrue(bundleRes.headers().firstValue("Content-Type").orElse("").contains("javascript"));
            }

            HttpResponse<String> methodRes = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/api/openapi.json"))
                            .POST(HttpRequest.BodyPublishers.noBody())
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(405, methodRes.statusCode());

            HttpResponse<String> missingAssetRes = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/swagger/assets/missing.js")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(404, missingAssetRes.statusCode());
        } finally {
            server.stop(0);
        }
    }

    private static void assertAllRefsResolve(JsonObject root, JsonElement node) {
        if (node.isJsonObject()) {
            JsonObject obj = node.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                if ("$ref".equals(entry.getKey())) {
                    String ref = entry.getValue().getAsString();
                    assertTrue(ref.startsWith("#/"), "External or malformed $ref: " + ref);
                    String[] segments = ref.substring(2).split("/");
                    JsonElement cursor = root;
                    for (String seg : segments) {
                        assertTrue(cursor.isJsonObject() && cursor.getAsJsonObject().has(seg),
                                "Broken $ref target: " + ref + " (missing segment '" + seg + "')");
                        cursor = cursor.getAsJsonObject().get(seg);
                    }
                } else {
                    assertAllRefsResolve(root, entry.getValue());
                }
            }
        } else if (node.isJsonArray()) {
            for (JsonElement item : node.getAsJsonArray()) {
                assertAllRefsResolve(root, item);
            }
        }
    }
}
