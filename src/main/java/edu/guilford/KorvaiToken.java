package edu.guilford;

public record KorvaiToken(String text, int matras, boolean rest, boolean unknown,
                          int inputPosition, int matraStart) {
    public KorvaiToken withMatraStart(int value) {
        return new KorvaiToken(text, matras, rest, unknown, inputPosition, value);
    }
}
