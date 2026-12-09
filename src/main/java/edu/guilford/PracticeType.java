package edu.guilford;

/** Kinds of practice item available in the training planner. */
public enum PracticeType {
    ADAVU("Adavu"),
    THALAM("Thalam"),
    PIECE("Piece"),
    TASK("Other");

    private final String displayName;

    PracticeType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
