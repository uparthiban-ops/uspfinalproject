package edu.guilford;

/** One parsed syllable or rest, with its duration and position in the input and tala timeline. */
public record KorvaiToken(String text, int matras, boolean rest, boolean unknown,
                          int inputPosition, int matraStart) {
    public KorvaiToken withMatraStart(int value) {
        return new KorvaiToken(text, matras, rest, unknown, inputPosition, value);
    }
}
