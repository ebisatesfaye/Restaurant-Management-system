package com.restaurant.controller;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.restaurant.config.DatabaseConfig;
import com.restaurant.util.ApiException;
import com.restaurant.util.HttpUtil;
import com.restaurant.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * Serves the OpenAPI 3.0.3 JSON specification (/api/openapi.json) and interactive
 * Swagger UI (/swagger, /docs) using plain Java HttpServer and WebJar static assets.
 */
public class SwaggerController extends BaseController {

    private static final String OPENAPI_RESOURCE = "/openapi.json";
    private static final String DEFAULT_WEBJAR_VERSION = "5.18.3";
    private static final String WEBJAR_POM_PROPS = "/META-INF/maven/org.webjars/swagger-ui/pom.properties";
    private static final Pattern SAFE_HOST_PATTERN = Pattern.compile("^[A-Za-z0-9._:\\[\\]-]+$");
    private static final Pattern SAFE_ASSET_NAME = Pattern.compile("^[A-Za-z0-9._-]+$");

    private static final Map<String, String> MIME_TYPES = Map.of(
            "html", "text/html; charset=UTF-8",
            "css", "text/css; charset=UTF-8",
            "js", "application/javascript; charset=UTF-8",
            "json", "application/json; charset=UTF-8",
            "map", "application/json; charset=UTF-8",
            "png", "image/png",
            "svg", "image/svg+xml"
    );

    private final String openApiTemplateJson;
    private final String webJarVersion;
    private final boolean webJarAvailable;

    public SwaggerController() {
        this.openApiTemplateJson = loadClasspathText(OPENAPI_RESOURCE);
        if (this.openApiTemplateJson == null) {
            throw new IllegalStateException("Missing classpath resource: " + OPENAPI_RESOURCE);
        }
        this.webJarVersion = detectWebJarVersion();
        this.webJarAvailable = hasClasspathResource(webJarAssetPath("swagger-ui-bundle.js"));
    }

    @Override
    protected void route(HttpExchange exchange, String method, String path) throws Exception {
        if (!"GET".equals(method)) {
            methodNotAllowed(exchange);
            return;
        }

        if ("/api/openapi.json".equals(path) || "/openapi.json".equals(path)) {
            String serverUrl = resolveServerUrl(exchange);
            byte[] jsonBytes = buildOpenApiJson(serverUrl).getBytes(StandardCharsets.UTF_8);
            HttpUtil.sendBytes(exchange, 200, "application/json; charset=UTF-8", jsonBytes);
            return;
        }

        if ("/docs".equals(path)) {
            HttpUtil.sendRedirect(exchange, "/swagger");
            return;
        }

        if ("/swagger".equals(path) || "/swagger/index.html".equals(path)) {
            byte[] htmlBytes = buildSwaggerHtml().getBytes(StandardCharsets.UTF_8);
            HttpUtil.sendBytes(exchange, 200, "text/html; charset=UTF-8", htmlBytes);
            return;
        }

        String assetPrefix = "/swagger/assets/";
        if (path.startsWith(assetPrefix)) {
            String filename = path.substring(assetPrefix.length());
            byte[] assetBytes = readWebJarAsset(filename);
            if (assetBytes == null) {
                throw ApiException.notFound("Swagger UI asset not found: " + filename);
            }
            HttpUtil.sendBytes(exchange, 200, resolveMimeType(filename), assetBytes);
            return;
        }

        throw ApiException.notFound("Swagger endpoint not found");
    }

    public String buildOpenApiJson(String serverUrl) {
        JsonObject root = JsonParser.parseString(openApiTemplateJson).getAsJsonObject();
        if (serverUrl != null && !serverUrl.isBlank()) {
            JsonArray servers = new JsonArray();
            JsonObject serverObj = new JsonObject();
            serverObj.addProperty("url", serverUrl);
            serverObj.addProperty("description", "Restaurant Management REST API Server");
            servers.add(serverObj);
            root.add("servers", servers);
        }
        return JsonUtil.toJson(root);
    }

    public String buildSwaggerHtml() {
        String cssHref = webJarAvailable
                ? "/swagger/assets/swagger-ui.css"
                : "https://unpkg.com/swagger-ui-dist@" + webJarVersion + "/swagger-ui.css";
        String bundleSrc = webJarAvailable
                ? "/swagger/assets/swagger-ui-bundle.js"
                : "https://unpkg.com/swagger-ui-dist@" + webJarVersion + "/swagger-ui-bundle.js";
        String presetSrc = webJarAvailable
                ? "/swagger/assets/swagger-ui-standalone-preset.js"
                : "https://unpkg.com/swagger-ui-dist@" + webJarVersion + "/swagger-ui-standalone-preset.js";
        String icon32Href = webJarAvailable
                ? "/swagger/assets/favicon-32x32.png"
                : "https://unpkg.com/swagger-ui-dist@" + webJarVersion + "/favicon-32x32.png";
        String icon16Href = webJarAvailable
                ? "/swagger/assets/favicon-16x16.png"
                : "https://unpkg.com/swagger-ui-dist@" + webJarVersion + "/favicon-16x16.png";

        return "<!DOCTYPE html>\n"
                + "<html lang=\"en\">\n"
                + "<head>\n"
                + "  <meta charset=\"UTF-8\">\n"
                + "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n"
                + "  <title>Restaurant Management API - Swagger UI</title>\n"
                + "  <link rel=\"stylesheet\" type=\"text/css\" href=\"" + cssHref + "\">\n"
                + "  <link rel=\"icon\" type=\"image/png\" href=\"" + icon32Href + "\" sizes=\"32x32\">\n"
                + "  <link rel=\"icon\" type=\"image/png\" href=\"" + icon16Href + "\" sizes=\"16x16\">\n"
                + "  <style>\n"
                + "    html { box-sizing: border-box; overflow-y: scroll; }\n"
                + "    *, *:before, *:after { box-sizing: inherit; }\n"
                + "    body { margin: 0; background: #fafafa; }\n"
                + "  </style>\n"
                + "</head>\n"
                + "<body>\n"
                + "  <div id=\"swagger-ui\"></div>\n"
                + "  <script src=\"" + bundleSrc + "\" charset=\"UTF-8\"></script>\n"
                + "  <script src=\"" + presetSrc + "\" charset=\"UTF-8\"></script>\n"
                + "  <script>\n"
                + "    window.onload = function() {\n"
                + "      window.ui = SwaggerUIBundle({\n"
                + "        url: '/api/openapi.json',\n"
                + "        dom_id: '#swagger-ui',\n"
                + "        deepLinking: true,\n"
                + "        persistAuthorization: true,\n"
                + "        displayRequestDuration: true,\n"
                + "        docExpansion: 'list',\n"
                + "        presets: [\n"
                + "          SwaggerUIBundle.presets.apis,\n"
                + "          SwaggerUIStandalonePreset\n"
                + "        ],\n"
                + "        plugins: [\n"
                + "          SwaggerUIBundle.plugins.DownloadUrl\n"
                + "        ],\n"
                + "        layout: 'StandaloneLayout'\n"
                + "      });\n"
                + "    };\n"
                + "  </script>\n"
                + "</body>\n"
                + "</html>\n";
    }

    public byte[] readWebJarAsset(String filename) throws IOException {
        if (filename == null
                || ".".equals(filename)
                || filename.contains("..")
                || !SAFE_ASSET_NAME.matcher(filename).matches()) {
            return null;
        }
        return loadClasspathBytes(webJarAssetPath(filename));
    }

    public boolean isWebJarAvailable() {
        return webJarAvailable;
    }

    public String getWebJarVersion() {
        return webJarVersion;
    }

    private String resolveServerUrl(HttpExchange exchange) {
        String host = exchange.getRequestHeaders().getFirst("Host");
        if (host != null) {
            host = host.trim();
            if (SAFE_HOST_PATTERN.matcher(host).matches()) {
                String proto = exchange.getRequestHeaders().getFirst("X-Forwarded-Proto");
                String scheme = ("https".equalsIgnoreCase(proto)) ? "https" : "http";
                return scheme + "://" + host;
            }
        }
        return "http://localhost:" + DatabaseConfig.getServerPort();
    }

    private String webJarAssetPath(String filename) {
        return "/META-INF/resources/webjars/swagger-ui/" + webJarVersion + "/" + filename;
    }

    private static String detectWebJarVersion() {
        try (InputStream in = SwaggerController.class.getResourceAsStream(WEBJAR_POM_PROPS)) {
            if (in != null) {
                Properties props = new Properties();
                props.load(in);
                String version = props.getProperty("version");
                if (version != null && !version.isBlank()) {
                    return version.trim();
                }
            }
        } catch (IOException ignored) {
            // Fall back to pinned version below.
        }
        return DEFAULT_WEBJAR_VERSION;
    }

    private static boolean hasClasspathResource(String path) {
        return SwaggerController.class.getResource(path) != null;
    }

    private static String loadClasspathText(String path) {
        try {
            byte[] bytes = loadClasspathBytes(path);
            return bytes != null ? new String(bytes, StandardCharsets.UTF_8) : null;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read classpath resource: " + path, e);
        }
    }

    private static byte[] loadClasspathBytes(String path) throws IOException {
        try (InputStream in = SwaggerController.class.getResourceAsStream(path)) {
            if (in == null) {
                return null;
            }
            return in.readAllBytes();
        }
    }

    private static String resolveMimeType(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot >= 0 && dot < filename.length() - 1) {
            String ext = filename.substring(dot + 1).toLowerCase();
            String mime = MIME_TYPES.get(ext);
            if (mime != null) {
                return mime;
            }
        }
        return "application/octet-stream";
    }
}
