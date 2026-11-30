package com.example.transactionsimporter;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DatabaseConfigTest {
    @Test
    void loadsDefaultsFromApplicationProperties() {
        assertEquals(new DatabaseConfig("jdbc:postgresql://localhost:5432/transactions", "transactions", "transactions"),
                DatabaseConfig.fromEnvironment(Map.of()));
    }

    @Test
    void environmentOverridesPropertiesAndBlankValuesUseDefaults() {
        assertEquals(new DatabaseConfig("jdbc:postgresql://db:5432/custom", "custom", "transactions"),
                DatabaseConfig.fromEnvironment(Map.of(
                        "DATABASE_URL", "jdbc:postgresql://db:5432/custom",
                        "DATABASE_USER", "custom",
                        "DATABASE_PASSWORD", "  ")));
    }
}