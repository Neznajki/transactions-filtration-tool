package com.example.transactionsimporter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CsvFolderCombinatorTest {
    @Test
    void preservesFilesAndSeparatesUnterminatedRecords(@TempDir Path folder) throws IOException {
        Files.writeString(folder.resolve("b.csv"), "x,y,z\r\n2,\"multi\nline\",3\r\n");
        Files.writeString(folder.resolve("a.CSV"), "a,b\n1,ä");
        Files.writeString(folder.resolve("empty.csv"), "");
        Files.writeString(folder.resolve("ignored.txt"), "ignored");
        Path output = folder.resolve("combined.csv");

        assertEquals(3, new CsvFolderCombinator().combine(folder, output));
        assertEquals("a,b\n1,ä\nx,y,z\r\n2,\"multi\nline\",3\r\n", Files.readString(output));
        assertThrows(IOException.class, () -> new CsvFolderCombinator().combine(folder, output));
        assertEquals("a,b\n1,ä\nx,y,z\r\n2,\"multi\nline\",3\r\n", Files.readString(output));
    }

    @Test
    void rejectsEmptyFolderWithoutCreatingOutput(@TempDir Path folder) {
        Path output = folder.resolve("combined.csv");
        assertThrows(IllegalArgumentException.class, () -> new CsvFolderCombinator().combine(folder, output));
        assertFalse(Files.exists(output));
    }
}