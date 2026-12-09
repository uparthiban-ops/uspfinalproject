package edu.guilford;

import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

/** Persists performance data with an input filter and atomic replacement for safer saves. */
public final class PerformanceStore {
    private PerformanceStore() { }

    public static PerformanceManager load(Path file) throws IOException {
        Objects.requireNonNull(file, "file");
        if (!Files.exists(file)) return new PerformanceManager();
        try (ObjectInputStream input = new ObjectInputStream(Files.newInputStream(file))) {
            input.setObjectInputFilter(ObjectInputFilter.Config.createFilter(
                    "maxdepth=32;maxrefs=100000;maxbytes=50000000;edu.guilford.*;java.base/*;!*"));
            Object value = input.readObject();
            if (value instanceof PerformanceManager manager) return manager;
            throw new IOException("Performance data has an unexpected format.");
        } catch (ClassNotFoundException | RuntimeException e) {
            throw new IOException("Could not read performance data: " + e.getMessage(), e);
        }
    }

    public static void save(Path file, PerformanceManager manager) throws IOException {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(manager, "manager");
        Path absolute = file.toAbsolutePath();
        Path parent = absolute.getParent();
        if (parent != null) Files.createDirectories(parent);
        // Serialize to a sibling temporary file before replacing the saved data.
        Path temporary = Files.createTempFile(parent, "performance-", ".tmp");
        try {
            try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(temporary))) {
                output.writeObject(manager);
            }
            try {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
