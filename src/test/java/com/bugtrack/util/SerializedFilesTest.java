package com.bugtrack.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SerializedFilesTest {

    @TempDir
    Path dir;

    @Test
    void anObjectSurvivesAWriteAndRead() throws IOException {
        Path file = dir.resolve("data.ser");
        SerializedFiles.write(file, new ArrayList<>(List.of("a", "b")));
        assertEquals(List.of("a", "b"), SerializedFiles.read(file, ArrayList.class, SerializedFiles.JAVA_BASICS));
    }

    @Test
    void missingFoldersAreCreatedAndFilesAreReplacedWithoutLeftovers() throws IOException {
        Path file = dir.resolve("nested/deeper/data.ser");
        SerializedFiles.write(file, new ArrayList<>(List.of("first")));
        SerializedFiles.write(file, new ArrayList<>(List.of("second")));

        assertEquals(List.of("second"), SerializedFiles.read(file, ArrayList.class, SerializedFiles.JAVA_BASICS));
        try (Stream<Path> files = Files.list(file.getParent())) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void classesOutsideTheAllowListAreRejected() throws IOException {
        Path file = dir.resolve("evil.ser");
        SerializedFiles.write(file, new File("somewhere"));
        assertThrows(IOException.class, () -> SerializedFiles.read(file, Object.class, SerializedFiles.JAVA_BASICS));
    }

    @Test
    void anObjectOfTheWrongTypeIsRejected() throws IOException {
        Path file = dir.resolve("data.ser");
        SerializedFiles.write(file, new ArrayList<>(List.of("a")));
        assertThrows(IOException.class, () -> SerializedFiles.read(file, HashMap.class, SerializedFiles.JAVA_BASICS));
    }

    @Test
    void corruptAndMissingFilesAreReportedAsIoErrors() throws IOException {
        Path corrupt = dir.resolve("corrupt.ser");
        Files.write(corrupt, new byte[] {1, 2, 3, 4});
        assertThrows(IOException.class, () -> SerializedFiles.read(corrupt, Object.class, SerializedFiles.JAVA_BASICS));
        assertThrows(IOException.class,
                () -> SerializedFiles.read(dir.resolve("missing.ser"), Object.class, SerializedFiles.JAVA_BASICS));
    }
}