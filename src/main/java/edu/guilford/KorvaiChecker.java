package edu.guilford;

import java.util.ArrayList;
import java.util.List;

/** Places parsed syllables into tala time and evaluates akshara, cycle, and target alignment. */
public final class KorvaiChecker {
    private KorvaiChecker() { }

    public static KorvaiCheckResult check(KorvaiCheckRequest request) {
        // A request applies one nadai throughout; mid-phrase nadai changes remain out of scope.
        int matrasPerAkshara = request.nadai().matrasPerAkshara();
        int cycle = Math.multiplyExact(request.tala().totalAksharas(), matrasPerAkshara);
        List<KorvaiToken> placed = new ArrayList<>();
        List<KorvaiSpan> spans = new ArrayList<>();
        List<UnknownSyllable> unknowns = new ArrayList<>();
        int cursor = request.startingOffsetMatras();

        // Expand each supported structure into one absolute matra timeline for validation and display.
        if (request.mode() == KorvaiStructureMode.FULL_KORVAI) {
            for (int index = 0; index < request.segments().size(); index++) {
                KorvaiParseResult segment = request.segments().get(index);
                unknowns.addAll(segment.unknownSyllables());
                int start = cursor;
                cursor = append(segment, placed, cursor);
                spans.add(new KorvaiSpan("Part " + (index + 1), start, cursor));
                if (index + 1 < request.segments().size()) cursor = appendGap(request.gapMatras(), placed, cursor);
            }
        } else {
            KorvaiParseResult phrase = request.segments().get(0);
            unknowns.addAll(phrase.unknownSyllables());
            int repeats = request.mode() == KorvaiStructureMode.REPEATED_PATTERN
                    ? request.repeatCount() : 1;
            for (int repeat = 0; repeat < repeats; repeat++) {
                int start = cursor;
                cursor = append(phrase, placed, cursor);
                spans.add(new KorvaiSpan("Repeat " + (repeat + 1), start, cursor));
                if (repeat + 1 < repeats) cursor = appendGap(request.gapMatras(), placed, cursor);
            }
        }

        // Derive alignment and span metrics from the final cursor after every phrase and gap is placed.
        int total = Math.subtractExact(cursor, request.startingOffsetMatras());
        int remainder = total % matrasPerAkshara;
        int landing = Math.floorMod(cursor, cycle);
        boolean landsOnSama = landing == 0;
        int fullAvartanams = total / cycle;
        int leftover = total % cycle;
        int firstVisibleCycle = Math.floorDiv(request.startingOffsetMatras(), cycle);
        int lastIncludedMatra = Math.subtractExact(cursor, 1);
        int lastVisibleCycle = Math.floorDiv(Math.max(request.startingOffsetMatras(), lastIncludedMatra), cycle);
        long rowCountLong = Math.max(1L, (long) lastVisibleCycle - firstVisibleCycle + 1);
        if (rowCountLong > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("The phrase spans too many avartanams to display.");
        }
        int rowCount = (int) rowCountLong;
        boolean targetMatches = request.targetAvartanams() == 0
                || cursor == (long) request.targetAvartanams() * cycle;
        boolean pass = remainder == 0 && landsOnSama && targetMatches && unknowns.isEmpty();
        String summary = summary(request, total, remainder, cycle, landing, landsOnSama, targetMatches, unknowns);
        String suggestion = suggestion(request, total, cycle, remainder, landing, targetMatches, unknowns);
        return new KorvaiCheckResult(pass, total, matrasPerAkshara, remainder, cycle,
                fullAvartanams, leftover, landing, landsOnSama, rowCount,
                request.startingOffsetMatras(), placed, spans, unknowns, summary, suggestion);
    }

    private static int append(KorvaiParseResult phrase, List<KorvaiToken> destination, int cursor) {
        for (KorvaiToken token : phrase.tokens()) {
            destination.add(token.withMatraStart(cursor));
            cursor = Math.addExact(cursor, token.matras());
        }
        return cursor;
    }

    private static int appendGap(int gap, List<KorvaiToken> destination, int cursor) {
        if (gap > 0) {
            destination.add(new KorvaiToken("Gap", gap, true, false, -1, cursor));
            cursor = Math.addExact(cursor, gap);
        }
        return cursor;
    }

    private static String summary(KorvaiCheckRequest request, int total, int remainder, int cycle,
                                  int landing, boolean landsOnSama, boolean targetMatches,
                                  List<UnknownSyllable> unknowns) {
        if (!unknowns.isEmpty()) return "Unknown syllables need a matra value before this check can pass.";
        if (remainder != 0) return "The phrase leaves " + remainder + " matra(s) beyond a whole akshara in "
                + request.nadai() + " nadai.";
        if (!landsOnSama) return "The phrase ends " + landing + " matra(s) after sama in a "
                + cycle + "-matra avartanam.";
        if (!targetMatches) return "It ends on sama, but the length does not match your target of "
                + request.targetAvartanams() + " avartanam(s).";
        return "The matras fit whole aksharas and the final phrase lands on sama.";
    }

    private static String suggestion(KorvaiCheckRequest request, int total, int cycle,
                                     int remainder, int landing, boolean targetMatches,
                                     List<UnknownSyllable> unknowns) {
        // Explain the first blocking condition and suggest a correction without changing the input.
        if (!unknowns.isEmpty()) {
            return "Assign a matra count to each unknown syllable, then check the korvai again.";
        }
        if (remainder != 0 && landing != 0) {
            return "Add " + (cycle - landing) + " matra(s) of rest/gap to land on sama; this also makes "
                    + "the total a whole number of " + request.nadai() + " aksharas.";
        }
        if (request.mode() == KorvaiStructureMode.REPEATED_PATTERN && request.repeatCount() > 1
                && request.targetAvartanams() > 0) {
            GapSolution solution = GapSolver.solve(request.segments().get(0).totalMatras(),
                    request.repeatCount(), request.startingOffsetMatras(), request.targetAvartanams(), cycle);
            if (solution.integral() && solution.gapMatras() >= 0) {
                return "For " + request.targetAvartanams() + " avartanam(s), use a "
                        + solution.gapMatras() + "-matra gap between repeats.";
            }
            return "No whole non-negative gap fits that target. " + solution.explanation();
        }
        if (remainder != 0) {
            return "Add " + (request.nadai().matrasPerAkshara() - remainder)
                    + " matra(s) to reach the next whole akshara, or adjust the phrase.";
        }
        if (landing != 0) {
            int add = cycle - landing;
            String remove = landing <= total ? " or remove " + landing + " matra(s)" : "";
            return "Add " + add + " matra(s) of rest/gap" + remove
                    + " to land on sama. The input has not been changed.";
        }
        if (!targetMatches) {
            long desired = (long) request.targetAvartanams() * cycle - request.startingOffsetMatras();
            return total < desired ? "Add " + (desired - total) + " matra(s) to reach the selected span."
                    : "Remove " + (total - desired) + " matra(s) to reach the selected span.";
        }
        return "Example: Adi Chatusra has 32 matras; an 8-matra phrase ×3 with two 4-matra gaps totals 32 and lands on sama.";
    }

    public record GapSolution(boolean integral, int gapMatras, String explanation) { }
}
