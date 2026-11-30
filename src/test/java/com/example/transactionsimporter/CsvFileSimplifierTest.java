package com.example.transactionsimporter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CsvFileSimplifierTest {
    @Test
    void convertsQuotedFieldsAndOpeningBalance(@TempDir Path folder) throws IOException {
        Path input = folder.resolve("input.csv");
        Path output = folder.resolve("output.csv");
        Files.writeString(input, "\uFEFFDatums,Arhīva kods,Detaļas,Apjoms, zime\n"
                + "01.01.2019,,Sākotnējais atlikums,\"0,00\",\n"
                + "26.04.2019,123,\"PRV | NESTE LATVIJA SIA | info, more\",\"3,49\",-\n"
                + "27.04.2019,124,\"A | B | \",10,+\n");

        new CsvFileSimplifier().simplify(input, output);

        assertEquals("\"\",Datums,Saņēmējs / Maksātājs,Informācija saņēmējam,Summa,Atlikums\n"
                + "\"\",01.01.2019,,Sākotnējais atlikums,\"0,00\",\n"
                + "\"\",26.04.2019,NESTE LATVIJA SIA,\"info, more\",\"-3,49\",\n"
                + "\"\",27.04.2019,B,,+10,\n", Files.readString(output));
    }

    @Test
    void rejectsMissingColumnsAndExistingOutput(@TempDir Path folder) throws IOException {
        Path input = folder.resolve("input.csv");
        Path output = folder.resolve("output.csv");
        Files.writeString(input, "Datums,Detaļas,Apjoms\n");
        assertThrows(IllegalArgumentException.class, () -> new CsvFileSimplifier().simplify(input, output));

        Files.writeString(input, "Datums,Detaļas,Apjoms,zime\n");
        Files.writeString(output, "keep");
        assertThrows(IOException.class, () -> new CsvFileSimplifier().simplify(input, output));
        assertEquals("keep", Files.readString(output));
    }
}