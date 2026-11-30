package com.example.transactionsimporter;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.io.PushbackReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class CsvFileReader {
    private static final CSVFormat CSV_FORMAT = CSVFormat.DEFAULT.builder()
            .setIgnoreEmptyLines(true)
            .get();

    public List<Map<String, String>> read(Path path) throws IOException {
        return read(path, List.of());
    }

    public List<Map<String, String>> read(Path path, List<String> requiredHeaders) throws IOException {
        try (PushbackReader reader = new PushbackReader(Files.newBufferedReader(path, StandardCharsets.UTF_8), 1)) {
            int firstCharacter = reader.read();
            if (firstCharacter != '\uFEFF' && firstCharacter != -1) {
                reader.unread(firstCharacter);
            }

            try (CSVParser parser = CSV_FORMAT.parse(reader)) {
                var records = parser.iterator();
                if (!records.hasNext()) {
                    throw new IllegalArgumentException(path.getFileName() + " is empty and has no CSV header");
                }

                CSVRecord headerRecord = records.next();
                List<String> headers = validateHeaders(path, headerRecord);
                for (String requiredHeader : requiredHeaders) {
                    if (!headers.contains(requiredHeader)) {
                        throw new IllegalArgumentException(path.getFileName() + " is missing required column: " + requiredHeader);
                    }
                }
                List<Map<String, String>> rows = new ArrayList<>();
                while (records.hasNext()) {
                    CSVRecord record = records.next();
                    if (record.size() != headers.size()) {
                        throw new IllegalArgumentException(path.getFileName() + " record " + record.getRecordNumber()
                                + " has " + record.size() + " fields; expected " + headers.size());
                    }

                    Map<String, String> row = new LinkedHashMap<>();
                    for (int i = 0; i < headers.size(); i++) {
                        row.put(headers.get(i), record.get(i));
                    }
                    rows.add(row);
                }
                return rows;
            }
        }
    }

    public List<Path> findCsvFiles(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            throw new IllegalArgumentException("CSV folder does not exist or is not a directory: " + folder);
        }

        try (var files = Files.list(folder)) {
            return files
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv"))
                    .sorted((first, second) -> first.getFileName().toString().compareTo(second.getFileName().toString()))
                    .toList();
        }
    }

    private List<String> validateHeaders(Path path, CSVRecord headerRecord) {
        List<String> headers = new ArrayList<>(headerRecord.size());
        Set<String> uniqueHeaders = new HashSet<>();
        for (int i = 0; i < headerRecord.size(); i++) {
            String header = headerRecord.get(i);
            if (header.isBlank() && i != 0) {
                throw new IllegalArgumentException(path.getFileName() + " has an empty column name at position " + (i + 1));
            }
            if (!uniqueHeaders.add(header)) {
                throw new IllegalArgumentException(path.getFileName() + " has a duplicate column name: " + header);
            }
            headers.add(header);
        }
        return headers;
    }
}
