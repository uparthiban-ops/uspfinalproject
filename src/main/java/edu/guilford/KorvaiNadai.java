package edu.guilford;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/** A nadai definition: how many matras make up one akshara. */
public final class KorvaiNadai implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final KorvaiNadai TISRA = new KorvaiNadai("tisra", "Tisra", 3);
    public static final KorvaiNadai CHATUSRA = new KorvaiNadai("chatusra", "Chatusra", 4);
    public static final KorvaiNadai KHANDA = new KorvaiNadai("khanda", "Khanda", 5);
    public static final KorvaiNadai MISRA = new KorvaiNadai("misra", "Misra", 7);
    public static final KorvaiNadai SANKEERNA = new KorvaiNadai("sankeerna", "Sankeerna", 9);
    private static final KorvaiNadai[] DEFAULTS = {
            TISRA, CHATUSRA, KHANDA, MISRA, SANKEERNA
    };

    private final String id;
    private final String displayName;
    private final int matrasPerAkshara;

    private KorvaiNadai(String id, String displayName, int matrasPerAkshara) {
        this.id = Objects.requireNonNull(id);
        if (displayName == null || displayName.isBlank())
            throw new IllegalArgumentException("Nadai name cannot be blank.");
        if (matrasPerAkshara < 1 || matrasPerAkshara > 64)
            throw new IllegalArgumentException("Matras per akshara must be between 1 and 64.");
        this.displayName = displayName.trim();
        this.matrasPerAkshara = matrasPerAkshara;
    }

    public static KorvaiNadai[] values() { return DEFAULTS.clone(); }

    public static KorvaiNadai custom(String name, int matrasPerAkshara) {
        return new KorvaiNadai(UUID.randomUUID().toString(), name, matrasPerAkshara);
    }

    static KorvaiNadai withId(String id, String name, int matrasPerAkshara) {
        return new KorvaiNadai(id, name, matrasPerAkshara);
    }

    public String id() { return id; }
    public String displayName() { return displayName; }
    public int matrasPerAkshara() { return matrasPerAkshara; }

    @Override public String toString() { return displayName; }

    @Override public boolean equals(Object other) {
        return other instanceof KorvaiNadai nadai && id.equals(nadai.id);
    }

    @Override public int hashCode() { return id.hashCode(); }
}
