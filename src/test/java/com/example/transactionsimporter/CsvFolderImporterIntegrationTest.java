package com.example.transactionsimporter;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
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

    @BeforeEach
    void cleanDatabase() {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .cleanDisabled(false).load().clean();
    }

    @Test
    void migratesImportsReplacesAndRollsBackAtomically(@TempDir Path folder) throws Exception {
        DatabaseConfig config = new DatabaseConfig(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        CsvFolderImporter importer = new CsvFolderImporter(config);
        Path transactions = folder.resolve("transactions.csv");
        Files.writeString(transactions, csv("1,01.01.2024,Alice,First,+10.00,100\n"));

        CsvFolderImporter.ImportSummary firstImport = importer.importFolder(folder);
        assertEquals(new CsvFolderImporter.ImportSummary(1, 1), firstImport);
        assertEquals(2, queryInt(config, "SELECT count(*) FROM flyway_schema_history WHERE success"));
        assertEquals(1, queryInt(config, "SELECT count(*) FROM files WHERE file_name = 'transactions.csv' AND last_import IS NOT NULL"));
        assertRecord(config, "transactions.csv", 1, "01.01.2024", "Alice", "First", "+10.00");

        Files.writeString(transactions, csv("1,02.01.2024,Bob,Updated,-12.00,88\n"
                + "2,not a date,Other,\"Info, more\",\"+5,00\",93\n"));
        CsvFolderImporter.ImportSummary repeatedImport = importer.importFolder(folder);
        assertEquals(new CsvFolderImporter.ImportSummary(1, 2), repeatedImport);
        assertEquals(2, queryInt(config, "SELECT count(*) FROM records"));
        assertEquals(1, queryInt(config, "SELECT count(*) FROM files"));
        assertRecord(config, "transactions.csv", 1, "02.01.2024", "Bob", "Updated", "-12.00");
        assertRecord(config, "transactions.csv", 2, "not a date", "Other", "Info, more", "+5,00");

        Files.writeString(folder.resolve("a-new.csv"), csv("1,03.01.2024,New,New,+3,96\n"));
        Files.writeString(transactions, csv("1,04.01.2024,Changed,Changed,+4,100\n"));
        Files.writeString(folder.resolve("z-invalid.csv"), csv("1,missing fields\n"));
        assertThrows(IllegalArgumentException.class, () -> importer.importFolder(folder));

        assertEquals(2, queryInt(config, "SELECT count(*) FROM records"));
        assertEquals(1, queryInt(config, "SELECT count(*) FROM files"));
        assertRecord(config, "transactions.csv", 1, "02.01.2024", "Bob", "Updated", "-12.00");
        assertRecord(config, "transactions.csv", 2, "not a date", "Other", "Info, more", "+5,00");
    }

    @Test
    void upgradesV1PreservingExistingData(@TempDir Path folder) throws Exception {
        DatabaseConfig config = new DatabaseConfig(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        Flyway.configure().dataSource(config.jdbcUrl(), config.username(), config.password())
                .target("1").load().migrate();
        try (var connection = DriverManager.getConnection(config.jdbcUrl(), config.username(), config.password());
             var statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO imported_files (filename, imported_at, record_count) "
                    + "VALUES ('legacy.csv', '2020-01-02 03:04:05+00', 1)");
            statement.executeUpdate("INSERT INTO transactions (filename, record_number, data) VALUES "
                    + "('legacy.csv', 1, '{\"Datums\":\"old date\",\"Saņēmējs / Maksātājs\":\"Legacy\","
                    + "\"Informācija saņēmējam\":\"Old info\",\"Summa\":\"-1,25\"}'::jsonb)");
        }

        assertEquals(new CsvFolderImporter.ImportSummary(0, 0), new CsvFolderImporter(config).importFolder(folder));
        assertEquals(2, queryInt(config, "SELECT count(*) FROM flyway_schema_history WHERE success"));
        assertEquals(1, queryInt(config, "SELECT count(*) FROM files WHERE file_name = 'legacy.csv' "
                + "AND last_import = '2020-01-02 03:04:05+00'::timestamptz"));
        assertEquals(1, queryInt(config, "SELECT count(*) FROM records"));
        assertRecord(config, "legacy.csv", 1, "old date", "Legacy", "Old info", "-1,25");
    }

    private String csv(String rows) {
        return "\"\",Datums,Saņēmējs / Maksātājs,Informācija saņēmējam,Summa,Atlikums\n" + rows;
    }

    private void assertRecord(DatabaseConfig config, String filename, int rowNumber,
                              String date, String recipient, String information, String amount) throws Exception {
        try (var connection = DriverManager.getConnection(config.jdbcUrl(), config.username(), config.password());
             var statement = connection.prepareStatement("SELECT r.datums, r.sanemejs, r.information, r.summa "
                     + "FROM records r JOIN files f ON r.file_id = f.id WHERE f.file_name = ? AND r.row_num = ?")) {
            statement.setString(1, filename);
            statement.setInt(2, rowNumber);
            try (var results = statement.executeQuery()) {
                org.junit.jupiter.api.Assertions.assertTrue(results.next(), "Missing record " + rowNumber + " in " + filename);
                assertEquals(date, results.getString(1));
                assertEquals(recipient, results.getString(2));
                assertEquals(information, results.getString(3));
                assertEquals(amount, results.getString(4));
                org.junit.jupiter.api.Assertions.assertFalse(results.next(), "Duplicate record");
            }
        }
    }

    private int queryInt(DatabaseConfig config, String sql) throws Exception {
        try (var connection = DriverManager.getConnection(config.jdbcUrl(), config.username(), config.password());
             var statement = connection.createStatement();
             var results = statement.executeQuery(sql)) {
            results.next();
            return results.getInt(1);
        }
    }

}
