package edu.guilford;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Maps normalized solkattu syllables or phrases to their matra counts. */
public final class SyllableLexicon implements Serializable {
    private static final long serialVersionUID = 1L;
    private final Map<String, Integer> syllables = new LinkedHashMap<>();

    public SyllableLexicon() { }

    public static SyllableLexicon defaults() {
        SyllableLexicon lexicon = new SyllableLexicon();
        for (String syllable : List.of("ta", "ka", "di", "mi", "ju", "na", "ki", "tha",
                "tham", "dhin", "gi", "tom", "dhom", "ri", "ku")) {
            lexicon.add(syllable, 1);
        }
        lexicon.add("ta ri ki ta", 4);
        lexicon.add("ta ka di mi", 4);
        lexicon.add("ta di gi na tom", 5);
        return lexicon;
    }

    public Map<String, Integer> entries() { return Map.copyOf(syllables); }

    public void add(String syllable, int matras) {
        String key = normalize(syllable);
        if (key.isEmpty() || matras < 1) {
            throw new IllegalArgumentException("Enter a syllable and a positive matra count.");
        }
        syllables.put(key, matras);
    }

    public boolean remove(String syllable) {
        return syllables.remove(normalize(syllable)) != null;
    }

    public Integer matrasFor(String syllable) {
        return syllables.get(normalize(syllable));
    }

    List<Map.Entry<String, Integer>> longestFirst() {
        // Prefer longer keys so a recognized multi-syllable phrase is not split into smaller pieces.
        return syllables.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Integer>>comparingInt(entry ->
                        entry.getKey().replace(" ", "").length()).reversed())
                .toList();
    }

    static String normalize(String value) {
        return Objects.requireNonNullElse(value, "").trim().toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");
    }
}
