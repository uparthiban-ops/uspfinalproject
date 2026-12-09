package edu.guilford;

import java.util.List;

/** Parsed syllable tokens plus any unresolved words or parser error. */
public record KorvaiParseResult(List<KorvaiToken> tokens, List<UnknownSyllable> unknownSyllables,
                                String error) {
    public KorvaiParseResult {
        tokens = List.copyOf(tokens);
        unknownSyllables = List.copyOf(unknownSyllables);
    }

    public boolean valid() { return error == null && !tokens.isEmpty(); }
    public int totalMatras() {
        int total = 0;
        for (KorvaiToken token : tokens) total = Math.addExact(total, token.matras());
        return total;
    }
}
