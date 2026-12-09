package edu.guilford;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** A named tala definition composed of ordered anga sections. */
public final class TalaDefinition implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id;
    private String name;
    private List<TalaAnga> angas;

    public TalaDefinition(String name, List<TalaAnga> angas) {
        this(UUID.randomUUID().toString(), name, angas);
    }

    public TalaDefinition(String id, String name, List<TalaAnga> angas) {
        this.id = Objects.requireNonNull(id, "id");
        setName(name);
        if (angas == null || angas.isEmpty()) throw new IllegalArgumentException("A tala needs at least one anga.");
        this.angas = List.copyOf(angas);
    }

    public String id() { return id; }
    public String name() { return name; }
    public List<TalaAnga> angas() { return angas; }
    public int totalAksharas() {
        // The cycle length is the sum of each anga's akshara count.
        int total = 0;
        for (TalaAnga anga : angas) total = Math.addExact(total, anga.aksharaCount());
        return total;
    }

    public void setName(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Tala name cannot be blank.");
        name = value.trim();
    }

    public void setAngas(List<TalaAnga> value) {
        if (value == null || value.isEmpty()) throw new IllegalArgumentException("A tala needs at least one anga.");
        angas = List.copyOf(value);
    }

    @Override public String toString() { return name + " (" + totalAksharas() + " aksharas)"; }
}
