package edu.guilford;

/** Tala section kinds and their traditional gesture descriptions for display. */
public enum TalaAngaType {
    LAGHU("Laghu", "Clap + finger counts"),
    DRUTAM("Drutam", "Clap + wave"),
    ANUDRUTAM("Anudrutam", "Clap"),
    CHAPU_GROUPING("Chapu grouping", "Traditional grouping"),
    CUSTOM("Custom anga", "Custom gesture");

    private final String displayName;
    private final String gesture;

    TalaAngaType(String displayName, String gesture) {
        this.displayName = displayName;
        this.gesture = gesture;
    }

    public String displayName() { return displayName; }
    public String gesture() { return gesture; }

    @Override public String toString() { return displayName; }
}
