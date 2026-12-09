package edu.guilford;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Exercises parsing, tala alignment, suggestions, and saved korvai persistence. */
class KorvaiCheckerTest {
    private final KorvaiManager manager = new KorvaiManager();
    private final TalaDefinition adi = manager.thalams().get(0);
    private final SyllableLexicon lexicon = manager.lexicon();

    @Test
    void adiChatusraPhraseRepeatedFourTimesLandsOnSama() {
        KorvaiParseResult phrase = KorvaiParser.parse("ta ka di mi ta ka ju na", lexicon);
        KorvaiCheckResult result = KorvaiChecker.check(request(adi, KorvaiNadai.CHATUSRA,
                KorvaiStructureMode.REPEATED_PATTERN, List.of(phrase), 4, 0, 0, 0));
        assertEquals(8, phrase.totalMatras());
        assertEquals(32, result.totalMatras());
        assertTrue(result.pass());
        assertTrue(result.landsOnSama());
        assertEquals(4, result.spans().size());
    }

    @Test
    void threeEightMatraPhrasesWithFourMatraGapsFitOneCycle() {
        KorvaiParseResult phrase = KorvaiParser.parse("ta ka di mi ta ka di mi", lexicon);
        KorvaiCheckResult result = KorvaiChecker.check(request(adi, KorvaiNadai.CHATUSRA,
                KorvaiStructureMode.REPEATED_PATTERN, List.of(phrase), 3, 4, 0, 1));
        assertEquals(32, result.totalMatras());
        assertTrue(result.pass());
    }

    @Test
    void twentyThreeMatrasFailsWithConcreteSamaSuggestion() {
        KorvaiParseResult phrase = KorvaiParser.parse("ta ka di mi ta ka di", lexicon);
        KorvaiCheckResult result = KorvaiChecker.check(request(adi, KorvaiNadai.CHATUSRA,
                KorvaiStructureMode.REPEATED_PATTERN, List.of(phrase), 3, 1, 0, 0));
        assertEquals(23, result.totalMatras());
        assertFalse(result.pass());
        assertNotNull(result.suggestion());
        assertTrue(result.suggestion().contains("9 matra"));
    }

    @Test
    void tisraRupakamCycleIsEighteenMatras() {
        TalaDefinition rupakam = findTala("Rupakam");
        KorvaiCheckResult result = KorvaiChecker.check(request(rupakam, KorvaiNadai.TISRA,
                KorvaiStructureMode.SINGLE_PHRASE,
                List.of(KorvaiParser.parse("ta", lexicon)), 1, 0, 0, 0));
        assertEquals(18, result.avartanamMatras());
    }

    @Test
    void atitaAndAnagataOffsetsAreSignedAndCanLandOnSama() {
        KorvaiParseResult phrase = KorvaiParser.parse("ta ka di mi", lexicon);
        KorvaiCheckResult anagata = KorvaiChecker.check(request(adi, KorvaiNadai.CHATUSRA,
                KorvaiStructureMode.SINGLE_PHRASE, List.of(phrase), 1, 0, 28, 0));
        KorvaiCheckResult atita = KorvaiChecker.check(request(adi, KorvaiNadai.CHATUSRA,
                KorvaiStructureMode.SINGLE_PHRASE, List.of(phrase), 1, 0, -4, 0));
        assertEquals(0, anagata.landingMatra());
        assertEquals(0, atita.landingMatra());
        assertTrue(anagata.pass());
        assertTrue(atita.pass());
    }

    @Test
    void restAndRepeatShorthandCountMatras() {
        assertEquals(5, KorvaiParser.parse("ta-ka,di", lexicon).totalMatras());
        KorvaiParseResult repeated = KorvaiParser.parse("(ta ka) x3", lexicon);
        assertTrue(repeated.valid());
        assertEquals(6, repeated.totalMatras());
    }

    @Test
    void noSpaceInputUsesGreedySyllableMatching() {
        KorvaiParseResult parsed = KorvaiParser.parse("takadimitakajuna", lexicon);
        assertTrue(parsed.valid());
        assertEquals(8, parsed.totalMatras());
        assertTrue(parsed.unknownSyllables().isEmpty());
    }

    @Test
    void unknownSyllablesAreReportedWithPosition() {
        KorvaiParseResult parsed = KorvaiParser.parse("ta blorf ka", lexicon);
        assertEquals(1, parsed.unknownSyllables().size());
        assertEquals("blorf", parsed.unknownSyllables().get(0).text());
        assertTrue(parsed.unknownSyllables().get(0).inputPosition() > 0);
    }

    @Test
    void gapSolverReportsFractionalGapWithoutRounding() {
        KorvaiChecker.GapSolution solution = GapSolver.solve(7, 3, 0, 1, 32);
        assertFalse(solution.integral());
        assertEquals(-1, solution.gapMatras());
        assertTrue(solution.explanation().contains("not a whole"));
        assertTrue(solution.explanation().contains("8-matra phrase"));
    }

    @Test
    void gapSolverSuggestsAnAlternativeWhenTheTargetNeedsANegativeGap() {
        KorvaiChecker.GapSolution solution = GapSolver.solve(100, 3, 0, 1, 32);
        assertFalse(solution.integral());
        assertEquals(-1, solution.gapMatras());
        assertTrue(solution.explanation().contains("negative gap"));
        assertTrue(solution.explanation().contains("10 avartanam"));
    }

    @Test
    void explicitMatraGroupsAreAccepted() {
        KorvaiParseResult parsed = KorvaiParser.parseExplicitMatraGroups("3 + 2 + 2");
        assertTrue(parsed.valid());
        assertEquals(7, parsed.totalMatras());
    }

    @Test
    void unknownSyllableCanBeAddedWithItsMatraValue() {
        KorvaiParseResult before = KorvaiParser.parse("ta ka dom ka", lexicon);
        assertEquals("dom", before.unknownSyllables().get(0).text());
        lexicon.add("dom", 3);
        KorvaiParseResult after = KorvaiParser.parse("ta ka dom ka", lexicon);
        assertTrue(after.unknownSyllables().isEmpty());
        assertEquals(6, after.totalMatras());
    }

    @Test
    void editableTheoryAndSavedKorvaisSurviveReload(@TempDir Path directory) throws IOException {
        KorvaiManager source = new KorvaiManager();
        TalaDefinition sourceAdi = source.thalams().get(0);
        KorvaiNadai customNadai = KorvaiNadai.custom("Custom six", 6);
        source.addNadai(customNadai);
        source.lexicon().add("custom syllable", 2);
        source.addTala(new TalaDefinition("My custom tala",
                List.of(new TalaAnga(TalaAngaType.CUSTOM, 3, "Custom clap"))));
        source.saveKorvai(new SavedKorvai("My korvai", sourceAdi.id(), KorvaiNadai.CHATUSRA,
                KorvaiStructureMode.SINGLE_PHRASE, "ta ka", 1, 0, 0, 0, "Test note"));
        Path data = directory.resolve("korvai.bin");
        KorvaiStore.save(data, source);
        KorvaiManager loaded = KorvaiStore.load(data);
        assertEquals(2, loaded.lexicon().matrasFor("custom syllable"));
        assertEquals(11, loaded.thalams().size());
        assertTrue(loaded.nadais().stream().anyMatch(nadai ->
                nadai.id().equals(customNadai.id()) && nadai.matrasPerAkshara() == 6));
        assertEquals("My korvai", loaded.savedKorvais().get(0).name());
    }

    @Test
    void customNadaiCanBeEditedAndUsedByTheChecker() {
        KorvaiNadai custom = KorvaiNadai.custom("Six count", 6);
        manager.addNadai(custom);
        manager.updateNadai(custom.id(), "Seventh count", 7);
        KorvaiNadai updated = manager.nadais().stream()
                .filter(nadai -> nadai.id().equals(custom.id())).findFirst().orElseThrow();
        KorvaiCheckResult result = KorvaiChecker.check(request(adi, updated,
                KorvaiStructureMode.EXPLICIT_MATRAS,
                List.of(KorvaiParser.parseExplicitMatraGroups("7")), 1, 0, 49, 0));
        assertEquals(56, result.avartanamMatras());
        assertTrue(result.pass());
    }

    @Test
    void invalidExplicitMatraGroupsAreNotAccepted() {
        assertFalse(KorvaiParser.parseExplicitMatraGroups("3 + x + 2").valid());
        assertThrows(IllegalArgumentException.class, () ->
                new TalaDefinition("Empty", List.of()));
    }

    private KorvaiCheckRequest request(TalaDefinition tala, KorvaiNadai nadai, KorvaiStructureMode mode,
                                       List<KorvaiParseResult> phrases, int repeats, int gap,
                                       int offset, int target) {
        return new KorvaiCheckRequest(tala, nadai, mode, phrases, repeats, gap, offset, target);
    }

    private TalaDefinition findTala(String name) {
        return manager.thalams().stream().filter(tala -> tala.name().equals(name)).findFirst().orElseThrow();
    }
}
