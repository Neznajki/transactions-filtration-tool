package com.example.transactionsimporter;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.Properties;

public record DatabaseConfig(String jdbcUrl, String username, String password) {
    public static DatabaseConfig fromEnvironment() {
        return fromEnvironment(System.getenv());
    }

    static DatabaseConfig fromEnvironment(Map<String, String> environment) {
        Properties properties = new Properties();
        try (InputStream input = DatabaseConfig.class.getResourceAsStream("/application.properties")) {
            if (input == null) {
                throw new IllegalStateException("application.properties not found");
            }
            properties.load(input);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to load application.properties", exception);
        }
        return new DatabaseConfig(
                environmentOrDefault(environment, "DATABASE_URL", properties, "database.url"),
                environmentOrDefault(environment, "DATABASE_USER", properties, "database.user"),
                environmentOrDefault(environment, "DATABASE_PASSWORD", properties, "database.password"));
    }

    private static String environmentOrDefault(Map<String, String> environment, String name,
                                               Properties properties, String propertyName) {
        String value = environment.get(name);
        if (value != null && !value.isBlank()) {
            return value;
        }
        value = properties.getProperty(propertyName);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing database property: " + propertyName);
        }
        return value;
    }
}
