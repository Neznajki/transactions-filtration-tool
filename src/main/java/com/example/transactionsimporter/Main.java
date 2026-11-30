package com.example.transactionsimporter;

import java.nio.file.Path;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Usage: java -jar transactions-filtration-tool-1.0.0.jar <csv-folder>");
            System.exit(2);
        }

        try {
            CsvFolderImporter.ImportSummary summary = new CsvFolderImporter(DatabaseConfig.fromEnvironment())
                    .importFolder(Path.of(args[0]));
            System.out.printf("Imported %d CSV file(s) and %d record(s).%n", summary.files(), summary.records());
        } catch (Exception exception) {
            System.err.println("Import failed: " + exception.getMessage());
            System.exit(1);
        }
    }
}
