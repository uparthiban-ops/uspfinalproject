package edu.guilford;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Converts entered solkattu text into matra-counted tokens using a syllable lexicon. */
public final class KorvaiParser {
    private static final int MAX_EXPANDED_TOKENS = 20_000;

    private KorvaiParser() { }

    public static KorvaiParseResult parse(String input, SyllableLexicon lexicon) {
        // Parse grouping and rests first, then resolve the raw words against known syllables.
        if (input == null || input.isBlank()) {
            return new KorvaiParseResult(List.of(), List.of(), "Enter a syllable phrase first.");
        }
        RawParser parser = new RawParser(input);
        List<RawToken> raw;
        try {
            raw = parser.parseSequence(false);
            if (parser.hasMore()) return failure("There is an unmatched closing parenthesis.");
        } catch (ParseException e) {
            return failure(e.getMessage());
        }
        if (raw.size() > MAX_EXPANDED_TOKENS) {
            return failure("That repeat expands to too many syllables. Reduce the repeat count.");
        }
        List<KorvaiToken> tokens;
        try {
            tokens = resolve(raw, lexicon);
        } catch (ArithmeticException | IllegalArgumentException e) {
            return failure(e.getMessage() == null ? "The phrase is too long to count safely." : e.getMessage());
        }
        if (tokens.isEmpty()) return new KorvaiParseResult(List.of(), List.of(), "The phrase contains no syllables or rests.");
        List<UnknownSyllable> unknowns = new ArrayList<>();
        for (int i = 0; i < tokens.size(); i++) {
            KorvaiToken token = tokens.get(i);
            if (token.unknown()) unknowns.add(new UnknownSyllable(token.text(), token.inputPosition(), i));
        }
        List<KorvaiToken> positioned = new ArrayList<>(tokens.size());
        int matra = 0;
        try {
            for (KorvaiToken token : tokens) {
                positioned.add(token.withMatraStart(matra));
                matra = Math.addExact(matra, token.matras());
            }
        } catch (ArithmeticException e) {
            return failure("The phrase is too long to count safely.");
        }
        return new KorvaiParseResult(positioned, unknowns, null);
    }

    public static KorvaiParseResult parseExplicitMatraGroups(String input) {
        if (input == null || input.isBlank()) {
            return failure("Enter matra groups such as 3 + 2 + 2.");
        }
        String expression = input.trim();
        if (!expression.matches("\\d+(?:\\s*(?:\\+|,)\\s*\\d+|\\s+\\d+)*")) {
            return failure("Use positive whole numbers separated by +, commas, or spaces (for example 3 + 2 + 2).");
        }
        String[] parts = expression.replace(',', ' ').replace('+', ' ').trim().split("\\s+");
        List<KorvaiToken> tokens = new ArrayList<>();
        int matraStart = 0;
        for (int index = 0; index < parts.length; index++) {
            try {
                int count = Integer.parseInt(parts[index]);
                if (count < 1) return failure("Each matra group must be a positive whole number.");
                tokens.add(new KorvaiToken("Group " + (index + 1), count, false, false,
                        input.indexOf(parts[index]), matraStart));
                matraStart = Math.addExact(matraStart, count);
            } catch (NumberFormatException | ArithmeticException e) {
                return failure("Use positive whole numbers separated by +, commas, or spaces (for example 3 + 2 + 2).");
            }
        }
        return new KorvaiParseResult(tokens, List.of(), null);
    }

    private static KorvaiParseResult failure(String message) {
        return new KorvaiParseResult(List.of(), List.of(), message);
    }

    private static List<KorvaiToken> resolve(List<RawToken> raw, SyllableLexicon lexicon) {
        // Longest-first matching preserves multi-syllable lexicon entries as single tokens.
        List<KorvaiToken> result = new ArrayList<>();
        List<Map.Entry<String, Integer>> entries = lexicon.longestFirst();
        int index = 0;
        while (index < raw.size()) {
            RawToken current = raw.get(index);
            if (current.rest()) {
                result.add(new KorvaiToken(current.text(), 1, true, false, current.position(), 0));
                index++;
                continue;
            }

            Map.Entry<String, Integer> phrase = matchSpacedEntry(raw, index, entries);
            if (phrase != null) {
                int wordCount = phrase.getKey().split(" ").length;
                result.add(new KorvaiToken(phrase.getKey(), phrase.getValue(), false, false,
                        current.position(), 0));
                index += wordCount;
                continue;
            }

            expandWord(current, entries, result);
            index++;
            if (result.size() > MAX_EXPANDED_TOKENS) {
                throw new IllegalArgumentException("That phrase contains too many syllables.");
            }
        }
        return result;
    }

    private static Map.Entry<String, Integer> matchSpacedEntry(
            List<RawToken> raw, int index, List<Map.Entry<String, Integer>> entries) {
        for (Map.Entry<String, Integer> entry : entries) {
            String[] parts = entry.getKey().split(" ");
            if (parts.length < 2 || index + parts.length > raw.size()) continue;
            boolean matches = true;
            for (int part = 0; part < parts.length; part++) {
                RawToken candidate = raw.get(index + part);
                if (candidate.rest() || !SyllableLexicon.normalize(candidate.text()).equals(parts[part])) {
                    matches = false;
                    break;
                }
            }
            if (matches) return entry;
        }
        return null;
    }

    private static void expandWord(RawToken raw, List<Map.Entry<String, Integer>> entries,
                                   List<KorvaiToken> result) {
        // Split a continuous word into known syllables, retaining unmatched spans for user review.
        String word = SyllableLexicon.normalize(raw.text()).replace(" ", "");
        int cursor = 0;
        while (cursor < word.length()) {
            Map.Entry<String, Integer> match = null;
            for (Map.Entry<String, Integer> entry : entries) {
                String key = entry.getKey().replace(" ", "");
                if (word.startsWith(key, cursor)) {
                    match = entry;
                    break;
                }
            }
            if (match != null) {
                result.add(new KorvaiToken(match.getKey(), match.getValue(), false, false,
                        raw.position() + cursor, 0));
                cursor += match.getKey().replace(" ", "").length();
                continue;
            }
            int unknownEnd = cursor + 1;
            while (unknownEnd < word.length() && !startsKnown(word, unknownEnd, entries)) unknownEnd++;
            String unknown = word.substring(cursor, unknownEnd);
            result.add(new KorvaiToken(unknown, 1, false, true, raw.position() + cursor, 0));
            cursor = unknownEnd;
        }
    }

    private static boolean startsKnown(String word, int cursor, List<Map.Entry<String, Integer>> entries) {
        for (Map.Entry<String, Integer> entry : entries) {
            if (word.startsWith(entry.getKey().replace(" ", ""), cursor)) return true;
        }
        return false;
    }

    private record RawToken(String text, int position, boolean rest) { }

    private static final class RawParser {
        private final String input;
        private int cursor;

        RawParser(String input) { this.input = input; }

        List<RawToken> parseSequence(boolean insideGroup) {
            // Recursively parse parenthesized groups and expand their repeat counts into raw tokens.
            List<RawToken> result = new ArrayList<>();
            while (true) {
                skipWhitespace();
                if (cursor >= input.length()) {
                    if (insideGroup) throw new ParseException("A parenthesized repeat is missing its closing ')'.");
                    return result;
                }
                char character = input.charAt(cursor);
                if (character == ')') {
                    if (!insideGroup) throw new ParseException("There is an unmatched closing parenthesis.");
                    cursor++;
                    return result;
                }
                if (character == '(') {
                    int groupPosition = cursor++;
                    List<RawToken> group = parseSequence(true);
                    skipWhitespace();
                    int repetitions = parseRepeatCount();
                    if (repetitions < 1) repetitions = 1;
                    if ((long) result.size() + (long) group.size() * repetitions > MAX_EXPANDED_TOKENS) {
                        throw new ParseException("That repeat expands to too many syllables. Reduce the repeat count.");
                    }
                    for (int repeat = 0; repeat < repetitions; repeat++) result.addAll(group);
                    if (result.size() > MAX_EXPANDED_TOKENS) {
                        throw new ParseException("That repeat expands to too many syllables. Reduce the repeat count.");
                    }
                    if (group.isEmpty() && groupPosition == cursor) {
                        throw new ParseException("Enter syllables inside the repeated group.");
                    }
                    continue;
                }
                if (isRepeatMarker()) {
                    throw new ParseException("Put a repeat count such as x3 after a parenthesized group.");
                }
                if (character == '-' || character == ',') {
                    cursor++;
                    result.add(new RawToken(Character.toString(character), cursor - 1, true));
                    continue;
                }
                int start = cursor;
                while (cursor < input.length()) {
                    char next = input.charAt(cursor);
                    if (Character.isWhitespace(next) || next == '(' || next == ')' || next == ','
                            || next == '-' || next == '*') break;
                    if ((next == 'x' || next == 'X') && cursor + 1 < input.length()
                            && Character.isDigit(input.charAt(cursor + 1))) break;
                    cursor++;
                }
                if (start == cursor) {
                    if (character == '*') throw new ParseException("Use '*3' after a parenthesized group to repeat it.");
                    cursor++;
                } else {
                    result.add(new RawToken(input.substring(start, cursor), start, false));
                }
            }
        }

        boolean hasMore() { skipWhitespace(); return cursor < input.length(); }

        private int parseRepeatCount() {
            skipWhitespace();
            if (cursor >= input.length()) return 1;
            int numberStart;
            if (input.charAt(cursor) == '*') {
                numberStart = ++cursor;
            } else if ((input.charAt(cursor) == 'x' || input.charAt(cursor) == 'X')
                    && cursor + 1 < input.length() && Character.isDigit(input.charAt(cursor + 1))) {
                numberStart = cursor + 1;
                cursor++;
            } else {
                return 1;
            }
            while (cursor < input.length() && Character.isDigit(input.charAt(cursor))) cursor++;
            if (numberStart == cursor) throw new ParseException("Add a repeat count after 'x' or '*'.");
            try {
                int count = Integer.parseInt(input.substring(numberStart, cursor));
                if (count < 1 || count > MAX_EXPANDED_TOKENS) {
                    throw new ParseException("Repeat count must be between 1 and " + MAX_EXPANDED_TOKENS + ".");
                }
                return count;
            } catch (NumberFormatException e) {
                throw new ParseException("That repeat count is too large.");
            }
        }

        private boolean isRepeatMarker() {
            return input.charAt(cursor) == '*' || (input.charAt(cursor) == 'x'
                    || input.charAt(cursor) == 'X') && cursor + 1 < input.length()
                    && Character.isDigit(input.charAt(cursor + 1));
        }

        private void skipWhitespace() {
            while (cursor < input.length() && Character.isWhitespace(input.charAt(cursor))) cursor++;
        }
    }

    private static final class ParseException extends RuntimeException {
        private static final long serialVersionUID = 1L;
        ParseException(String message) { super(message); }
    }
}
