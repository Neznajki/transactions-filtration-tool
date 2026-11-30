 package com.example.transactionsimporter;

import java.io.IOException;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

public final class CsvFolderCombinator {
    public static void main(String[] args) {
        if (args.length != 2) {
            System.err.println("Usage: CsvFolderCombinator <csv-folder> <output-file>");
            System.exit(2);
        }

        try {
            int count = new CsvFolderCombinator().combine(Path.of(args[0]), Path.of(args[1]));
            System.out.printf("Combined %d CSV file(s) into %s.%n", count, args[1]);
        } catch (Exception exception) {
            System.err.println("Combination failed: " + exception.getMessage());
            System.exit(1);
        }
    }

    public int combine(Path folder, Path output) throws IOException {
        List<Path> files = new CsvFileReader().findCsvFiles(folder);
        if (files.isEmpty()) {
            throw new IllegalArgumentException("No CSV files found in: " + folder);
        }

        if (Files.exists(output)) {
            Files.delete(output);
        }

        try (BufferedWriter destination = Files.newBufferedWriter(output, StandardOpenOption.CREATE_NEW)) {
            String header = null;
            for (Path file : files) {
                try (BufferedReader source = Files.newBufferedReader(file)) {
                    String line;
                    while ((line = source.readLine()) != null) {
                        if (header == null) {
                            header = line;
                        } else if (line.contains("Saņēmējs / Maksātājs")) {
                            continue;
                        }
                        destination.write(line);
                        destination.write('\n');
                    }
                }
            }
        }
        return files.size();
    }
}