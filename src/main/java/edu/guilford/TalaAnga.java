package edu.guilford;

import java.io.Serializable;
import java.util.Objects;

/** One counted section of a tala, with an optional label for custom theory. */
public record TalaAnga(TalaAngaType type, int aksharaCount, String label) implements Serializable {
    public TalaAnga {
        Objects.requireNonNull(type, "type");
        label = Objects.requireNonNullElse(label, "");
        if (aksharaCount < 1 || aksharaCount > 10_000) {
            throw new IllegalArgumentException("An anga must contain between 1 and 10,000 aksharas.");
        }
    }

    public TalaAnga(TalaAngaType type, int aksharaCount) {
        this(type, aksharaCount, "");
    }
}
