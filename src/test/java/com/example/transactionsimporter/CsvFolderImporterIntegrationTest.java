package com.example.transactionsimporter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Testcontainers(disabledWithoutDocker = true)
class CsvFolderImporterIntegrationTest {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @Test
    void migratesImportsReplacesAndRollsBackAtomically(@TempDir Path folder) throws Exception {
        DatabaseConfig config = new DatabaseConfig(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        CsvFolderImporter importer = new CsvFolderImporter(config);
        Path transactions = folder.resolve("transactions.csv");
        Files.writeString(transactions, "id,amount\n1,10.00\n");

        CsvFolderImporter.ImportSummary firstImport = importer.importFolder(folder);
        assertEquals(new CsvFolderImporter.ImportSummary(1, 1), firstImport);
        assertEquals(1, queryInt(config, "SELECT count(*) FROM flyway_schema_history WHERE success"));
        assertEquals(1, queryInt(config, "SELECT count(*) FROM transactions"));

        Files.writeString(transactions, "id,amount\n1,12.00\n2,5.00\n");
        CsvFolderImporter.ImportSummary repeatedImport = importer.importFolder(folder);
        assertEquals(new CsvFolderImporter.ImportSummary(1, 2), repeatedImport);
        assertEquals(2, queryInt(config, "SELECT count(*) FROM transactions"));
        assertEquals(1, queryInt(config, "SELECT count(*) FROM imported_files"));
        assertEquals("12.00", queryString(config,
                "SELECT data ->> 'amount' FROM transactions WHERE record_number = 1"));

        Files.writeString(folder.resolve("a-new.csv"), "id\n3\n");
        Files.writeString(folder.resolve("z-invalid.csv"), "id,amount\n4\n");
        assertThrows(IllegalArgumentException.class, () -> importer.importFolder(folder));

        assertEquals(2, queryInt(config, "SELECT count(*) FROM transactions"));
        assertEquals(1, queryInt(config, "SELECT count(*) FROM imported_files"));
        assertEquals("12.00", queryString(config,
                "SELECT data ->> 'amount' FROM transactions WHERE record_number = 1"));
    }

    private int queryInt(DatabaseConfig config, String sql) throws Exception {
        try (var connection = DriverManager.getConnection(config.jdbcUrl(), config.username(), config.password());
             var statement = connection.createStatement();
             var results = statement.executeQuery(sql)) {
            results.next();
            return results.getInt(1);
        }
    }

    private String queryString(DatabaseConfig config, String sql) throws Exception {
        try (var connection = DriverManager.getConnection(config.jdbcUrl(), config.username(), config.password());
             var statement = connection.createStatement();
             var results = statement.executeQuery(sql)) {
            results.next();
            return results.getString(1);
        }
    }
}
