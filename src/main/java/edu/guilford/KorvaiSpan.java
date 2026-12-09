package edu.guilford;

/** Matra interval marking a phrase part or repeat in the korvai grid. */
public record KorvaiSpan(String label, int startMatra, int endMatra) {
    public int lengthMatras() { return endMatra - startMatra; }
}
