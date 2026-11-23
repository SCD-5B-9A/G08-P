package com.bugtrack.util;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InvalidClassException;
import java.io.InvalidObjectException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Writes and reads Java-serialized files safely. Files are written to a temporary file first and
 * then moved into place, so a crash never leaves a half-written file. Files are read through an
 * allow-list filter: only the classes the caller names can be created, and the size is limited,
 * so a tampered file cannot make the program build unexpected objects.
 */
public final class SerializedFiles {

    /** Filter pattern allowing the basic Java classes that collections, numbers and dates are made of. */
    public static final String JAVA_BASICS = "java.lang.*;java.util.*;java.time.*";

    private static final String LIMITS = "maxdepth=20;maxrefs=10000;maxbytes=1048576;maxarray=100000;";

    private SerializedFiles() {
    }

    /**
     * Writes an object to a file, replacing the file if it exists.
     *
     * @param file  the target file; missing folders are created
     * @param value the object to write
     * @throws IOException if the file cannot be written
     */
    public static void write(Path file, Serializable value) throws IOException {
        Path absolute = file.toAbsolutePath();
        Files.createDirectories(absolute.getParent());
        Path temp = Files.createTempFile(absolute.getParent(), "snapshot-", ".tmp");
        try {
            try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
                out.writeObject(value);
            }
            try {
                Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * Reads an object from a file, creating only classes the caller allows.
     *
     * @param file           the file to read
     * @param type           the expected type of the object
     * @param allowedClasses the classes that may be created, as an {@link ObjectInputFilter}
     *                       pattern such as {@code "java.util.*;com.example.Thing"}; everything
     *                       else is rejected
     * @param <T>            the expected type
     * @return the object
     * @throws IOException if the file cannot be read, is corrupt, contains a class that is not
     *                     allowed or does not hold an object of the expected type
     */
    public static <T> T read(Path file, Class<T> type, String allowedClasses) throws IOException {
        ObjectInputFilter filter = ObjectInputFilter.Config.createFilter(LIMITS + allowedClasses + ";!*");
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            in.setObjectInputFilter(filter);
            Object value = in.readObject();
            if (!type.isInstance(value)) {
                throw new InvalidObjectException("Expected " + type.getSimpleName() + " but the file holds something else");
            }
            return type.cast(value);
        } catch (ClassNotFoundException e) {
            throw new InvalidClassException("Unknown class in file: " + e.getMessage());
        }
    }
}