package com.example.transactionsimporter;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public final class CsvFolderImporter {
    private final DatabaseConfig databaseConfig;
    private final CsvFileReader csvFileReader;
    private final ObjectMapper objectMapper;

    public CsvFolderImporter(DatabaseConfig databaseConfig) {
        this(databaseConfig, new CsvFileReader(), new ObjectMapper());
    }

    CsvFolderImporter(DatabaseConfig databaseConfig, CsvFileReader csvFileReader, ObjectMapper objectMapper) {
        this.databaseConfig = databaseConfig;
        this.csvFileReader = csvFileReader;
        this.objectMapper = objectMapper;
    }

    public ImportSummary importFolder(Path folder) throws Exception {
        List<Path> csvFiles = csvFileReader.findCsvFiles(folder);
        migrateDatabase();

        try (Connection connection = DriverManager.getConnection(
                databaseConfig.jdbcUrl(), databaseConfig.username(), databaseConfig.password())) {
            connection.setAutoCommit(false);
            try {
                int recordCount = 0;
                for (Path csvFile : csvFiles) {
                    List<Map<String, String>> rows = csvFileReader.read(csvFile);
                    recordCount += replaceFileRecords(connection, csvFile.getFileName().toString(), rows);
                }
                connection.commit();
                return new ImportSummary(csvFiles.size(), recordCount);
            } catch (Exception exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }
                throw exception;
            }
        }
    }

    private void migrateDatabase() {
        Flyway.configure()
                .dataSource(databaseConfig.jdbcUrl(), databaseConfig.username(), databaseConfig.password())
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    private int replaceFileRecords(Connection connection, String filename, List<Map<String, String>> rows)
            throws SQLException, IOException {
        try (PreparedStatement upsertFile = connection.prepareStatement(
                "INSERT INTO imported_files (filename, record_count) VALUES (?, 0) "
                        + "ON CONFLICT (filename) DO UPDATE SET imported_at = CURRENT_TIMESTAMP, record_count = 0");
             PreparedStatement deleteRecords = connection.prepareStatement(
                     "DELETE FROM transactions WHERE filename = ?");
             PreparedStatement insertRecord = connection.prepareStatement(
                     "INSERT INTO transactions (filename, record_number, data) VALUES (?, ?, ?::jsonb)")) {
            upsertFile.setString(1, filename);
            upsertFile.executeUpdate();
            deleteRecords.setString(1, filename);
            deleteRecords.executeUpdate();

            for (int i = 0; i < rows.size(); i++) {
                insertRecord.setString(1, filename);
                insertRecord.setInt(2, i + 1);
                insertRecord.setString(3, objectMapper.writeValueAsString(rows.get(i)));
                insertRecord.addBatch();
            }
            insertRecord.executeBatch();

            try (PreparedStatement updateCount = connection.prepareStatement(
                    "UPDATE imported_files SET record_count = ? WHERE filename = ?")) {
                updateCount.setInt(1, rows.size());
                updateCount.setString(2, filename);
                updateCount.executeUpdate();
            }
        }
        return rows.size();
    }

    public record ImportSummary(int files, int records) {
    }
}
