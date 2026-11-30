package com.example.transactionsimporter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CsvFileReaderTest {
    private final CsvFileReader reader = new CsvFileReader();

    @Test
    void readsQuotedFieldsAndUtf8Bom(@TempDir Path folder) throws IOException {
        Path csv = folder.resolve("transactions.csv");
        Files.writeString(csv, "\uFEFFid,description\n1,\"coffee, beans\"\n2,\"line one\nline two\"\n");

        List<Map<String, String>> rows = reader.read(csv);

        assertEquals(2, rows.size());
        assertEquals("coffee, beans", rows.get(0).get("description"));
        assertEquals("line one\nline two", rows.get(1).get("description"));
    }

    @Test
    void rejectsBlankAndDuplicateHeaders(@TempDir Path folder) throws IOException {
        Path blankHeader = folder.resolve("blank.csv");
        Files.writeString(blankHeader, "id,\n1,value\n");
        Path duplicateHeader = folder.resolve("duplicate.csv");
        Files.writeString(duplicateHeader, "id,id\n1,2\n");

        assertThrows(IllegalArgumentException.class, () -> reader.read(blankHeader));
        assertThrows(IllegalArgumentException.class, () -> reader.read(duplicateHeader));
    }

    @Test
    void acceptsBlankFirstHeaderAndChecksRequiredHeadersForEmptyFiles(@TempDir Path folder) throws IOException {
        Path csv = folder.resolve("transactions.csv");
        Files.writeString(csv, "\"\",Datums,Summa\n,01.01.2020,10\n");
        assertEquals("01.01.2020", reader.read(csv, List.of("Datums", "Summa")).get(0).get("Datums"));

        Files.writeString(csv, "\"\",Datums\n");
        assertThrows(IllegalArgumentException.class, () -> reader.read(csv, List.of("Datums", "Summa")));
    }

    @Test
    void rejectsRowsWithDifferentFieldCount(@TempDir Path folder) throws IOException {
        Path csv = folder.resolve("wrong-width.csv");
        Files.writeString(csv, "id,amount\n1\n");

        assertThrows(IllegalArgumentException.class, () -> reader.read(csv));
    }

    @Test
    void selectsOnlyDirectCsvFilesInNameOrder(@TempDir Path folder) throws IOException {
        Files.createDirectory(folder.resolve("nested"));
        Files.writeString(folder.resolve("b.csv"), "id\n2\n");
        Files.writeString(folder.resolve("A.CSV"), "id\n1\n");
        Files.writeString(folder.resolve("notes.txt"), "not a CSV");
        Files.writeString(folder.resolve("nested").resolve("child.csv"), "id\n3\n");

        List<Path> files = reader.findCsvFiles(folder);

        assertEquals(List.of("A.CSV", "b.csv"), files.stream()
                .map(path -> path.getFileName().toString())
                .toList());
    }

    @Test
    void rejectsANonDirectoryAsInput(@TempDir Path folder) {
        assertThrows(IllegalArgumentException.class, () -> reader.findCsvFiles(folder.resolve("missing")));
    }
}
