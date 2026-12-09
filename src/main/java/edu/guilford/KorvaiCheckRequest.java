package edu.guilford;

import java.util.List;
import java.util.Objects;

/** Validated inputs to one korvai timing and structure calculation. */
public record KorvaiCheckRequest(TalaDefinition tala, KorvaiNadai nadai,
                                 KorvaiStructureMode mode, List<KorvaiParseResult> segments,
                                 int repeatCount, int gapMatras, int startingOffsetMatras,
                                 int targetAvartanams) {
    public KorvaiCheckRequest {
        Objects.requireNonNull(tala, "tala");
        Objects.requireNonNull(nadai, "nadai");
        Objects.requireNonNull(mode, "mode");
        segments = List.copyOf(segments);
        if (segments.isEmpty()) throw new IllegalArgumentException("Enter at least one phrase.");
        if (repeatCount < 1) throw new IllegalArgumentException("Repeat count must be at least one.");
        if (gapMatras < 0) throw new IllegalArgumentException("Gap cannot be negative.");
        if (targetAvartanams < 0) throw new IllegalArgumentException("Target avartanams cannot be negative.");
        if (mode == KorvaiStructureMode.FULL_KORVAI && segments.stream().anyMatch(segment -> !segment.valid())) {
            throw new IllegalArgumentException("Enter a valid phrase on every korvai line.");
        }
        if (mode != KorvaiStructureMode.FULL_KORVAI && !segments.get(0).valid()) {
            throw new IllegalArgumentException("Enter a valid phrase.");
        }
    }
}
