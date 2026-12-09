package edu.guilford;

/** Location of a syllable the lexicon could not count, for editing and validation feedback. */
public record UnknownSyllable(String text, int inputPosition, int tokenIndex) {
}
