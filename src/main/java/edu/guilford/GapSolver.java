package edu.guilford;

import java.util.LinkedHashSet;
import java.util.Set;

/** Calculates a whole-matra gap between repeated phrases to fit a target tala span. */
public final class GapSolver {
    private GapSolver() { }

    public static KorvaiChecker.GapSolution solve(int phraseMatras, int repeats, int startingOffset,
                                                 int targetAvartanams, int avartanamMatras) {
        if (phraseMatras < 0 || repeats < 1 || targetAvartanams < 1 || avartanamMatras < 1) {
            throw new IllegalArgumentException("Phrase length, repeats, target avartanams, and cycle must be valid.");
        }
        if (repeats == 1) {
            long requiredGap = (long) targetAvartanams * avartanamMatras - startingOffset - phraseMatras;
            return new KorvaiChecker.GapSolution(requiredGap == 0, 0,
                    requiredGap == 0 ? "No gap is needed for one repeat." : "One repeat has no between-repeat gap to solve.");
        }
        // Total span = repeats * phrase length + (repeats - 1) * gap; solve for the gap.
        long numerator = (long) targetAvartanams * avartanamMatras - startingOffset
                - (long) repeats * phraseMatras;
        int denominator = repeats - 1;
        boolean integral = numerator % denominator == 0;
        if (integral) {
            long gap = numerator / denominator;
            if (gap >= 0 && gap <= Integer.MAX_VALUE) {
                return new KorvaiChecker.GapSolution(true, (int) gap,
                        "A whole-matra gap fits the target.");
            }
            if (gap < 0) {
                return new KorvaiChecker.GapSolution(false, -1,
                        "The calculation gives a negative gap, so the phrase is too long for that target."
                                + nearbyCombinations(phraseMatras, repeats, startingOffset,
                                        targetAvartanams, avartanamMatras));
            }
            return new KorvaiChecker.GapSolution(false, -1,
                    "The calculated gap exceeds the supported size."
                            + nearbyCombinations(phraseMatras, repeats, startingOffset,
                                    targetAvartanams, avartanamMatras));
        }
        return new KorvaiChecker.GapSolution(false, -1,
                "The calculation gives " + numerator + "/" + denominator
                        + " matras per gap, not a whole non-negative number."
                        + nearbyCombinations(phraseMatras, repeats, startingOffset,
                                targetAvartanams, avartanamMatras));
    }

    private static String nearbyCombinations(int phraseMatras, int repeats, int startingOffset,
                                             int targetAvartanams, int avartanamMatras) {
        // Offer a few nearby whole-gap solutions when the requested combination cannot fit exactly.
        Set<String> suggestions = new LinkedHashSet<>();
        int[] lengthChanges = {1, -1, 2, -2, 3, -3, 4, -4, 5, -5};
        for (int lengthChange : lengthChanges) {
            if (suggestions.size() >= 3) break;
            long adjustedLength = (long) phraseMatras + lengthChange;
            if (adjustedLength < 0 || adjustedLength > Integer.MAX_VALUE) continue;
            for (int cycleChange = -16; cycleChange <= 16 && suggestions.size() < 3; cycleChange++) {
                long target = (long) targetAvartanams + cycleChange;
                if (target < 1 || target > Integer.MAX_VALUE) continue;
                long numerator = target * avartanamMatras - startingOffset
                        - (long) repeats * adjustedLength;
                long divisor = repeats - 1L;
                if (numerator % divisor != 0) continue;
                long gap = numerator / divisor;
                if (gap >= 0 && gap <= Integer.MAX_VALUE) {
                    suggestions.add("For a " + adjustedLength + "-matra phrase and "
                            + target + " avartanam(s), use a " + gap + "-matra gap.");
                }
            }
        }
        return suggestions.isEmpty() ? " Try changing the phrase length or target avartanams."
                : " Nearby options: " + String.join(" ", suggestions);
    }
}
