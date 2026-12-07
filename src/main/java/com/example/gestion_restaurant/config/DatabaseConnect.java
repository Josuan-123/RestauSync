package com.example.gestion_restaurant.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Centralizes database settings so credentials never live in application source. */
public final class DatabaseConnect {
    private static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/Gestion_de_restaurant";
    private static final Properties LOCAL_SETTINGS = loadLocalSettings();
    private DatabaseConnect() { }

    public static Connection getConnection() throws SQLException {
        String url = setting("restaurant.db.url", "DB_URL", "restaurant.db.url", DEFAULT_URL);
        String user = setting("restaurant.db.user", "DB_USER", "restaurant.db.user", "postgres");
        String password = setting("restaurant.db.password", "DB_PASSWORD", "restaurant.db.password", "");
        return DriverManager.getConnection(url, user, password);
    }

    public static String setting(String property, String environment, String localKey, String fallback) {
        String value = System.getProperty(property);
        if (value == null || value.trim().isEmpty()) value = System.getenv(environment);
        if (value == null || value.trim().isEmpty()) value = LOCAL_SETTINGS.getProperty(localKey);
        return value == null ? fallback : value;
    }

    private static Properties loadLocalSettings() {
        Properties settings = new Properties();
        String configuredPath = System.getProperty("restaurant.db.config");
        if (configuredPath != null && !configuredPath.isBlank()) {
            readSettings(Path.of(configuredPath), settings);
        }

        searchForLocalSettings(Path.of(System.getProperty("user.dir", ".")), settings);
        searchForLocalSettings(Path.of(System.getProperty("user.home", "."), "IdeaProjects", "Gestion_restaurant"), settings);
        try {
            URI classesLocation = DatabaseConnect.class.getProtectionDomain().getCodeSource().getLocation().toURI();
            searchForLocalSettings(Path.of(classesLocation), settings);
        } catch (Exception ignored) {
            // Packaged deployments may expose a virtual class location; environment settings still work there.
        }
        return settings;
    }

    private static void searchForLocalSettings(Path start, Properties settings) {
        Path current = Files.isDirectory(start) ? start : start.getParent();
        while (current != null) {
            Path config = current.resolve(".idea").resolve("restaurant-db.properties");
            if (Files.isRegularFile(config)) {
                readSettings(config, settings);
                return;
            }
            current = current.getParent();
        }
    }

    private static void readSettings(Path config, Properties settings) {
        if (!Files.isRegularFile(config)) return;
        try (InputStream input = Files.newInputStream(config)) {
            settings.load(input);
        } catch (IOException ignored) {
            // Missing local settings fall back to environment variables or JVM properties.
        }
    }
}
