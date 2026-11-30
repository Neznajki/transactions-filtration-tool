package com.example.transactionsimporter;

public record DatabaseConfig(String jdbcUrl, String username, String password) {
    public static DatabaseConfig fromEnvironment() {
        return new DatabaseConfig(
                environmentOrDefault("DATABASE_URL", "jdbc:postgresql://localhost:5432/transactions"),
                environmentOrDefault("DATABASE_USER", "transactions"),
                environmentOrDefault("DATABASE_PASSWORD", "transactions"));
    }

    private static String environmentOrDefault(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
