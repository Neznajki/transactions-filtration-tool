 package com.example.transactionsimporter;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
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

        try (OutputStream destination = Files.newOutputStream(output, StandardOpenOption.CREATE_NEW)) {
            int lastByte = -1;
            byte[] buffer = new byte[8192];
            for (Path file : files) {
                try (InputStream source = Files.newInputStream(file)) {
                    int length = source.read(buffer);
                    if (length == -1) {
                        continue;
                    }
                    if (lastByte != -1 && lastByte != '\n' && lastByte != '\r') {
                        destination.write('\n');
                    }
                    do {
                        destination.write(buffer, 0, length);
                        lastByte = buffer[length - 1] & 0xff;
                    } while ((length = source.read(buffer)) != -1);
                }
            }
        }
        return files.size();
    }
}