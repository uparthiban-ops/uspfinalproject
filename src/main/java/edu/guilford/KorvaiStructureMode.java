package edu.guilford;

/** Structure options controlling how the checker repeats and groups entered phrases. */
public enum KorvaiStructureMode {
    SINGLE_PHRASE("Single phrase"),
    REPEATED_PATTERN("Repeated phrase + gap"),
    FULL_KORVAI("Full korvai · one segment per line"),
    EXPLICIT_MATRAS("Explicit matra groups");

    private final String label;

    KorvaiStructureMode(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
