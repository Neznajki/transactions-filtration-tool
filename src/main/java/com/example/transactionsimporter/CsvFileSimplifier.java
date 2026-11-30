package com.example.transactionsimporter;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.io.PushbackReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

public final class CsvFileSimplifier {
    private static final List<String> REQUIRED_COLUMNS = List.of("Datums", "Detaļas", "Apjoms", "zime");

    public static void main(String[] args) {
        if (args.length != 2) {
            System.err.println("Usage: CsvFileSimplifier <input-file> <output-file>");
            System.exit(2);
        }
        try {
            new CsvFileSimplifier().simplify(Path.of(args[0]), Path.of(args[1]));
        } catch (Exception exception) {
            System.err.println("Simplification failed: " + exception.getMessage());
            System.exit(1);
        }
    }

    public void simplify(Path input, Path output) throws IOException {
        CSVFormat inputFormat = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true)
                .setTrim(true).get();
        if (Files.exists(output)) {
            Files.delete(output);
        }
        var i = 1;
        try (PushbackReader reader = new PushbackReader(Files.newBufferedReader(input, StandardCharsets.UTF_8), 1)) {
            int first = reader.read();
            if (first != -1 && first != '\uFEFF') {
                reader.unread(first);
            }
            try (CSVParser parser = inputFormat.parse(reader)) {
                for (String column : REQUIRED_COLUMNS) {
                    if (!parser.getHeaderMap().containsKey(column)) {
                        throw new IllegalArgumentException("Missing required CSV column: " + column);
                    }
                }
                try (Writer writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                     CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT.builder().setRecordSeparator("\n").get())) {
                    writer.write("\"\",Datums,Saņēmējs / Maksātājs,Informācija saņēmējam,Summa,Atlikums\n");
                    for (CSVRecord record : parser) {
                        if (!record.isConsistent()) {
                            throw new IllegalArgumentException("CSV record " + record.getRecordNumber() + " has an unexpected number of fields");
                        }
                        String[] details = record.get("Detaļas").split("\\|", -1);
                        String recipient = details.length > 1 ? details[1].trim() : "";
                        String information = details[details.length - 1].trim();
                        String zime = record.get("zime");
                        if (zime.isEmpty()) {
                            zime = "+";
                        }
                        printer.printRecord(i++, record.get("Datums"), recipient, information,
                                zime + record.get("Apjoms"), "");
                    }
                }
            }
        }
    }
}