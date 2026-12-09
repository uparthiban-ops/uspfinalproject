package edu.guilford;

/** Immutable library entry describing one adavu and the set it belongs to. */
record Adavu(String name, String setName, String jathi, String notes) {
    Adavu {
        if (name.isBlank() || setName.isBlank() || jathi.isBlank() || notes.isBlank()) {
            throw new IllegalArgumentException("An adavu needs a name, part, jathi, and notes.");
        }
    }
}
