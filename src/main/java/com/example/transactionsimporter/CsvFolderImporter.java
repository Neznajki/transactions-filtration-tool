package com.example.transactionsimporter;

import org.flywaydb.core.Flyway;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public final class CsvFolderImporter {
    private static final List<String> REQUIRED_COLUMNS = List.of(
            "Datums", "Saņēmējs / Maksātājs", "Informācija saņēmējam", "Summa");
    private final DatabaseConfig databaseConfig;
    private final CsvFileReader csvFileReader;

    public CsvFolderImporter(DatabaseConfig databaseConfig) {
        this(databaseConfig, new CsvFileReader());
    }

    CsvFolderImporter(DatabaseConfig databaseConfig, CsvFileReader csvFileReader) {
        this.databaseConfig = databaseConfig;
        this.csvFileReader = csvFileReader;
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
                    List<Map<String, String>> rows = csvFileReader.read(csvFile, REQUIRED_COLUMNS);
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
            throws SQLException {
        try (PreparedStatement upsertFile = connection.prepareStatement(
                "INSERT INTO files (file_name) VALUES (?) "
                        + "ON CONFLICT (file_name) DO UPDATE SET last_import = CURRENT_TIMESTAMP RETURNING id");
             PreparedStatement deleteRecords = connection.prepareStatement(
                     "DELETE FROM records WHERE file_id = ?");
             PreparedStatement insertRecord = connection.prepareStatement(
                     "INSERT INTO records (file_id, row_num, datums, sanemejs, information, summa) VALUES (?, ?, ?, ?, ?, ?)")) {
            upsertFile.setString(1, filename);
            int fileId;
            try (var result = upsertFile.executeQuery()) {
                result.next();
                fileId = result.getInt(1);
            }
            deleteRecords.setInt(1, fileId);
            deleteRecords.executeUpdate();

            for (int i = 0; i < rows.size(); i++) {
                Map<String, String> row = rows.get(i);
                insertRecord.setInt(1, fileId);
                insertRecord.setInt(2, i + 1);
                insertRecord.setString(3, row.get("Datums"));
                insertRecord.setString(4, row.get("Saņēmējs / Maksātājs"));
                insertRecord.setString(5, row.get("Informācija saņēmējam"));
                insertRecord.setString(6, row.get("Summa"));
                insertRecord.addBatch();
            }
            insertRecord.executeBatch();
        }
        return rows.size();
    }

    public record ImportSummary(int files, int records) {
    }
}
