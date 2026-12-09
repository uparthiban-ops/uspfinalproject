package edu.guilford;

import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

/** Reads and writes the korvai manager as a filtered, atomically replaced data file. */
public final class KorvaiStore {
    private KorvaiStore() { }

    public static KorvaiManager load(Path file) throws IOException {
        Objects.requireNonNull(file, "file");
        if (!Files.exists(file)) return new KorvaiManager();
        try (ObjectInputStream input = new ObjectInputStream(Files.newInputStream(file))) {
            input.setObjectInputFilter(ObjectInputFilter.Config.createFilter(
                    "maxdepth=32;maxrefs=100000;maxbytes=50000000;edu.guilford.*;java.base/*;!*"));
            Object value = input.readObject();
            if (value instanceof KorvaiManager manager) return manager;
            throw new IOException("Korvai data has an unexpected format.");
        } catch (ClassNotFoundException | RuntimeException e) {
            throw new IOException("Could not read korvai data: " + e.getMessage(), e);
        }
    }

    public static void save(Path file, KorvaiManager manager) throws IOException {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(manager, "manager");
        Path absolute = file.toAbsolutePath();
        Path parent = absolute.getParent();
        if (parent != null) Files.createDirectories(parent);
        // Write beside the destination, then replace it atomically to avoid partial saves.
        Path temporary = Files.createTempFile(parent, "korvai-", ".tmp");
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
