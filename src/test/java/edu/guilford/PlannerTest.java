package edu.guilford;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Verifies practice recurrence generation and one-off edit/delete exception behavior. */
class PlannerTest {
    @TempDir
    Path tempDir;

    @Test
    void editingRecurringOccurrencePersistsChangesWithoutRestoringOriginal() throws IOException {
        Path dataFile = tempDir.resolve("planner.txt");
        Planner planner = plannerWithMondayRecurrence(dataFile);
        planner.materializeRecurringThrough(LocalDate.of(2025, 1, 6));
        PracticeItem original = planner.itemsOn(LocalDate.of(2025, 1, 6)).get(0);
        planner.setCompleted(original, true);
        original = planner.itemsOn(LocalDate.of(2025, 1, 6)).get(0);

        PracticeItem edited = new PracticeItem("Arangetram piece", PracticeType.PIECE,
                LocalDate.of(2025, 1, 7), "slow", 8, false);
        planner.updateItem(original, edited);
        planner.save();

        Planner reloaded = new Planner(dataFile);
        reloaded.load();
        reloaded.materializeRecurringThrough(LocalDate.of(2025, 1, 13));

        assertEquals(0, reloaded.itemsOn(LocalDate.of(2025, 1, 6)).size());
        assertEquals(new PracticeItem("Arangetram piece", PracticeType.PIECE,
                LocalDate.of(2025, 1, 7), "slow", 8, true),
                reloaded.itemsOn(LocalDate.of(2025, 1, 7)).get(0));
        assertEquals(1, reloaded.itemsOn(LocalDate.of(2025, 1, 13)).size());
    }

    @Test
    void deletingRecurringOccurrencePersistsWithoutRemovingFutureOccurrences() throws IOException {
        Path dataFile = tempDir.resolve("planner.txt");
        Planner planner = plannerWithMondayRecurrence(dataFile);
        planner.materializeRecurringThrough(LocalDate.of(2025, 1, 6));
        planner.removeItem(planner.itemsOn(LocalDate.of(2025, 1, 6)).get(0));
        planner.save();

        Planner reloaded = new Planner(dataFile);
        reloaded.load();
        reloaded.materializeRecurringThrough(LocalDate.of(2025, 1, 13));

        assertEquals(0, reloaded.itemsOn(LocalDate.of(2025, 1, 6)).size());
        assertEquals(1, reloaded.itemsOn(LocalDate.of(2025, 1, 13)).size());
    }

    private Planner plannerWithMondayRecurrence(Path dataFile) {
        Planner planner = new Planner(dataFile);
        planner.addRecurrence(new RecurringPractice("Bharatanatyam practice", PracticeType.ADAVU,
                "medium", 4, LocalDate.of(2025, 1, 6), EnumSet.of(DayOfWeek.MONDAY)));
        return planner;
    }
}
