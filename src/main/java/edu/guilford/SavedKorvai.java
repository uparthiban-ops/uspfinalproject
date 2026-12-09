package edu.guilford;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Snapshot of the inputs needed to reopen a named korvai in the checker. */
public final class SavedKorvai implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id = UUID.randomUUID().toString();
    private final String name;
    private final String talaId;
    private final KorvaiNadai nadai;
    private final KorvaiStructureMode mode;
    private final String phraseText;
    private final int repeatCount;
    private final int gapMatras;
    private final int startingOffsetMatras;
    private final int targetAvartanams;
    private final String notes;
    private final Instant savedAt = Instant.now();

    public SavedKorvai(String name, String talaId, KorvaiNadai nadai, KorvaiStructureMode mode,
                       String phraseText, int repeatCount, int gapMatras, int startingOffsetMatras,
                       int targetAvartanams, String notes) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Saved korvai name cannot be blank.");
        this.name = name.trim();
        this.talaId = Objects.requireNonNull(talaId);
        this.nadai = Objects.requireNonNull(nadai);
        this.mode = Objects.requireNonNull(mode);
        this.phraseText = Objects.requireNonNullElse(phraseText, "");
        this.repeatCount = repeatCount;
        this.gapMatras = gapMatras;
        this.startingOffsetMatras = startingOffsetMatras;
        this.targetAvartanams = targetAvartanams;
        this.notes = Objects.requireNonNullElse(notes, "");
    }

    public String id() { return id; }
    public String name() { return name; }
    public String talaId() { return talaId; }
    public KorvaiNadai nadai() { return nadai; }
    public KorvaiStructureMode mode() { return mode; }
    public String phraseText() { return phraseText; }
    public int repeatCount() { return repeatCount; }
    public int gapMatras() { return gapMatras; }
    public int startingOffsetMatras() { return startingOffsetMatras; }
    public int targetAvartanams() { return targetAvartanams; }
    public String notes() { return notes; }
    public Instant savedAt() { return savedAt; }
}
