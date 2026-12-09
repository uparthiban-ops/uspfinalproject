package edu.guilford;

import java.util.List;

/** Immutable calculation output consumed by the checker summary and tala-grid views. */
public record KorvaiCheckResult(boolean pass, int totalMatras, int matrasPerAkshara,
                                int aksharaRemainder, int avartanamMatras,
                                int fullAvartanams, int leftoverMatras,
                                int landingMatra, boolean landsOnSama, int rowCount,
                                int startingOffsetMatras, List<KorvaiToken> tokens,
                                List<KorvaiSpan> spans, List<UnknownSyllable> unknownSyllables,
                                String summary, String suggestion) {
    public KorvaiCheckResult {
        tokens = List.copyOf(tokens);
        spans = List.copyOf(spans);
        unknownSyllables = List.copyOf(unknownSyllables);
    }
}
