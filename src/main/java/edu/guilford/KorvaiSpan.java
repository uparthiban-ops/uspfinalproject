package edu.guilford;

public record KorvaiSpan(String label, int startMatra, int endMatra) {
    public int lengthMatras() { return endMatra - startMatra; }
}
