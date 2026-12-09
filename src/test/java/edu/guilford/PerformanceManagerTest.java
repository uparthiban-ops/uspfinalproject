package edu.guilford;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.EnumSet;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Covers performance-domain rules such as deadlines, checklists, schedules, and persistence. */
class PerformanceManagerTest {
    @Test
    void dueDateIsEventDatePlusOffset() {
        ChecklistItem item = new ChecklistItem("Fit costume", ChecklistCategory.COSTUME, -30, 0);
        assertEquals(LocalDate.of(2026, 8, 2), item.dueDate(LocalDate.of(2026, 9, 1)));
    }

    @Test
    void changingEventDateRecomputesDueDates() {
        PerformanceEvent event = new PerformanceManager().createEvent("Recital",
                PerformanceEventType.RECITAL, LocalDate.of(2026, 9, 1),
                null, LocalTime.of(18, 0), "Hall", "");
        ChecklistItem item = event.checklist().get(0);
        LocalDate originalDueDate = item.dueDate(event.date());
        event.setDate(LocalDate.of(2026, 9, 11));
        assertEquals(originalDueDate.plusDays(10), item.dueDate(event.date()));
    }

    @Test
    void checklistDeadlineCanBeEditedAndRemainsRelativeToEventDate() {
        ChecklistItem item = new ChecklistItem("Fit costume", ChecklistCategory.COSTUME, -30, 0);
        LocalDate eventDate = LocalDate.of(2026, 9, 1);
        LocalDate editedDeadline = LocalDate.of(2026, 8, 15);
        item.setDueDate(eventDate, editedDeadline);
        assertEquals(editedDeadline, item.dueDate(eventDate));
        assertEquals(editedDeadline.plusDays(10), item.dueDate(eventDate.plusDays(10)));
    }

    @Test
    void taskAssigneeRequiresNameAndValidEmailTogether() {
        ChecklistItem item = new ChecklistItem("Fit costume", ChecklistCategory.COSTUME, -30, 0);
        assertThrows(IllegalArgumentException.class, () -> item.setAssignee("Guru", ""));
        assertThrows(IllegalArgumentException.class, () -> item.setAssignee("Guru", "not-an-email"));
        item.setAssignee("Guru", "guru@example.com");
        assertEquals("Guru", item.assigneeName());
        assertEquals("guru@example.com", item.assigneeEmail());
    }

    @Test
    void eventChecklistAndTemplateAreIndependent() {
        PerformanceManager manager = new PerformanceManager();
        ChecklistTemplate template = manager.template(PerformanceEventType.CLASS_SHOW);
        PerformanceEvent event = manager.createEvent("Class showcase", PerformanceEventType.CLASS_SHOW,
                LocalDate.of(2026, 12, 1), null, null, "", "");
        String originalTitle = event.checklist().get(0).title();
        template.items().get(0).setTitle("Template-only change");
        assertEquals(originalTitle, event.checklist().get(0).title());
        event.checklist().get(0).setTitle("Event-only change");
        assertNotEquals("Event-only change", template.items().get(0).title());
    }

    @Test
    void completedChecklistItemsSortAfterOpenItems() {
        PerformanceEvent event = new PerformanceManager().createEvent("Recital",
                PerformanceEventType.RECITAL, LocalDate.of(2026, 9, 1),
                null, null, "", "");
        ChecklistItem first = event.checklist().get(0);
        first.setDone(true);
        assertTrue(event.checklist().get(event.checklist().size() - 1).isDone());
        assertEquals(first.id(), event.checklist().get(event.checklist().size() - 1).id());
    }

    @Test
    void costumeAndPieceTotalsCountPackedPieces() {
        PerformanceEvent event = new PerformanceManager().createEvent("Competition",
                PerformanceEventType.COMPETITION, LocalDate.of(2026, 12, 1),
                null, null, "", "");
        PerformanceCostume costume = event.addCostume("Blue");
        costume.addPiece("Blouse").setPacked(true);
        costume.addPiece("Fan");
        PerformanceCostume secondCostume = event.addCostume("Red");
        secondCostume.addPiece("Pyjama").setPacked(true);
        assertEquals(2, event.costumes().size());
        assertEquals(3, event.totalCostumePieces());
        assertEquals(2, event.packedCostumePieces());
    }

    @Test
    void countdownCoversUpcomingTodayStartedAndPastStates() {
        PerformanceEvent event = new PerformanceManager().createEvent("Recital",
                PerformanceEventType.RECITAL, LocalDate.of(2026, 12, 8),
                null, LocalTime.of(20, 0), "", "");
        assertEquals(PerformanceCountdown.State.UPCOMING,
                PerformanceCountdown.forEvent(event, LocalDateTime.of(2026, 12, 7, 20, 0)).state());
        assertEquals(PerformanceCountdown.State.TODAY,
                PerformanceCountdown.forEvent(event, LocalDateTime.of(2026, 12, 8, 19, 0)).state());
        assertTrue(PerformanceCountdown.forEvent(event,
                LocalDateTime.of(2026, 12, 8, 19, 0)).label().contains("h"));
        assertEquals(PerformanceCountdown.State.SHOW_STARTED,
                PerformanceCountdown.forEvent(event, LocalDateTime.of(2026, 12, 8, 20, 0)).state());
        assertEquals(PerformanceCountdown.State.PAST,
                PerformanceCountdown.forEvent(event, LocalDateTime.of(2026, 12, 9, 0, 0)).state());
    }

    @Test
    void runtimeAddsOrderedPieceDurations() {
        PerformanceEvent event = new PerformanceManager().createEvent("Recital",
                PerformanceEventType.RECITAL, LocalDate.of(2026, 12, 1), null, null, "", "");
        event.addMargamPiece("Alarippu", "", "", Duration.ofMinutes(5), "");
        event.addMargamPiece("Varnam", "", "", Duration.ofMinutes(25), "");
        assertEquals("30 min 0 sec", event.estimatedRuntime().toString());
    }

    @Test
    void margamPiecesCanMoveUpAndDownInRunningOrder() {
        PerformanceEvent event = new PerformanceManager().createEvent("Recital",
                PerformanceEventType.RECITAL, LocalDate.of(2026, 12, 1), null, null, "", "");
        event.addMargamPiece("Alarippu", "", "", Duration.ofMinutes(5), "");
        MargamPiece jatiswaram = event.addMargamPiece("Jatiswaram", "", "", Duration.ofMinutes(8), "");
        event.addMargamPiece("Varnam", "", "", Duration.ofMinutes(25), "");

        event.moveMargamPiece(jatiswaram.id(), 0);
        assertEquals(List.of("Jatiswaram", "Alarippu", "Varnam"),
                event.margamOrder().stream().map(MargamPiece::name).toList());

        event.moveMargamPiece(jatiswaram.id(), 2);
        assertEquals(List.of("Alarippu", "Varnam", "Jatiswaram"),
                event.margamOrder().stream().map(MargamPiece::name).toList());
        assertEquals(List.of(0, 1, 2), event.margamOrder().stream().map(MargamPiece::order).toList());
    }

    @Test
    void everyEventTypeHasDefaultItemsForEachCategory() {
        PerformanceManager manager = new PerformanceManager();
        for (PerformanceEventType type : PerformanceEventType.values()) {
            EnumSet<ChecklistCategory> categories = EnumSet.noneOf(ChecklistCategory.class);
            manager.template(type).items().forEach(item -> categories.add(item.category()));
            assertEquals(EnumSet.allOf(ChecklistCategory.class), categories, type.name());
        }
    }

    @Test
    void calendarIncludesShowAndOffsetDueDates() {
        PerformanceManager manager = new PerformanceManager();
        PerformanceEvent event = manager.createEvent("Recital", PerformanceEventType.RECITAL,
                LocalDate.of(2020, 4, 20), null, LocalTime.of(18, 30), "Hall", "");
        LocalDate dueDate = event.checklist().get(0).dueDate(event.date());
        List<PerformanceCalendarEntry> dueEntries = manager.getCalendarEntries(dueDate, dueDate);
        assertTrue(dueEntries.stream().anyMatch(entry ->
                entry.type() == PerformanceCalendarEntry.EntryType.CHECKLIST));
        List<PerformanceCalendarEntry> showEntries = manager.getCalendarEntries(event.date(), event.date());
        assertTrue(showEntries.stream().anyMatch(entry ->
                entry.type() == PerformanceCalendarEntry.EntryType.PERFORMANCE));
    }

    @Test
    void storePreservesEventsAndTemplateEdits(@TempDir Path directory) throws IOException {
        PerformanceManager manager = new PerformanceManager();
        manager.template(PerformanceEventType.CLASS_SHOW).items().get(0).setDueOffsetDays(-20);
        PerformanceEvent event = manager.createEvent("Show", PerformanceEventType.CLASS_SHOW,
                LocalDate.of(2027, 1, 12), null, LocalTime.NOON, "Studio", "Bring props");
        event.checklist().get(0).setAssignee("Guru", "guru@example.com");
        Path store = directory.resolve("performance.bin");
        PerformanceStore.save(store, manager);
        PerformanceManager loaded = PerformanceStore.load(store);
        assertEquals(1, loaded.events().size());
        assertEquals("Bring props", loaded.events().get(0).notes());
        assertEquals("Guru", loaded.events().get(0).checklist().get(0).assigneeName());
        assertEquals("guru@example.com", loaded.events().get(0).checklist().get(0).assigneeEmail());
        assertEquals(-20, loaded.template(PerformanceEventType.CLASS_SHOW).items().get(0).dueOffsetDays());
    }

    @Test
    void logisticsChecklistPersistsItemPersonAndCompletion(@TempDir Path directory) throws IOException {
        PerformanceManager manager = new PerformanceManager();
        PerformanceEvent event = manager.createEvent("Show", PerformanceEventType.CLASS_SHOW,
                LocalDate.of(2027, 1, 12), null, LocalTime.NOON, "Studio", "");
        ChecklistItem item = event.addLogistics("Props", "Meera");
        item.setDone(true);
        ChecklistItem checklistLogistics = new ChecklistItem("Confirm transport",
                ChecklistCategory.LOGISTICS, 0, event.checklist().size());
        checklistLogistics.setResponsiblePerson("Anita");
        event.addChecklistItem(checklistLogistics);
        Path store = directory.resolve("performance.bin");

        PerformanceStore.save(store, manager);
        PerformanceEvent loadedEvent = PerformanceStore.load(store).findEvent(event.id());
        ChecklistItem loadedItem = loadedEvent.logisticsChecklist().stream()
                .filter(value -> value.title().equals("Props")).findFirst().orElseThrow();

        assertEquals("Props", loadedItem.title());
        assertEquals("Meera", loadedItem.responsiblePerson());
        assertTrue(loadedItem.isDone());
        assertTrue(loadedEvent.logisticsChecklist().stream()
                .anyMatch(value -> value.title().equals("Confirm transport")));
        assertTrue(loadedEvent.logistics().containsAll(List.of("Props", "Confirm transport")));
        assertEquals(loadedEvent.checklist().stream()
                        .filter(value -> value.category() == ChecklistCategory.LOGISTICS)
                        .map(ChecklistItem::id).toList(),
                loadedEvent.logisticsChecklist().stream().map(ChecklistItem::id).toList());
    }

    @Test
    void runOfShowEntriesCanBeEditedReorderedAndPersisted(@TempDir Path directory) throws IOException {
        PerformanceManager manager = new PerformanceManager();
        PerformanceEvent event = manager.createEvent("Show", PerformanceEventType.CLASS_SHOW,
                LocalDate.of(2027, 1, 12), null, LocalTime.NOON, "Studio", "");
        RunOfShowEntry puja = event.addRunOfShowEntry();
        puja.setValueAt(RunOfShowEntry.START_TIME, "2:30 PM");
        puja.setValueAt(RunOfShowEntry.EVENT, "Standard Puja");
        puja.setValueAt(RunOfShowEntry.PERSON, "Samhitha + Akka");
        RunOfShowEntry seating = event.addRunOfShowEntry();
        seating.setValueAt(RunOfShowEntry.START_TIME, "3:30 PM");
        seating.setValueAt(RunOfShowEntry.DURATION_MINUTES, "15");
        seating.setValueAt(RunOfShowEntry.EVENT, "Start Seating");
        int cueColumn = event.addRunOfShowColumn("Lighting Cue");
        puja.setValueAt(cueColumn, "Warm white");
        int temporaryColumn = event.addRunOfShowColumn("Temporary");
        seating.setValueAt(temporaryColumn, "Remove this column");
        event.removeRunOfShowColumn(temporaryColumn);

        event.moveRunOfShowEntry(1, 0);
        Path store = directory.resolve("performance.bin");
        PerformanceStore.save(store, manager);
        PerformanceEvent loadedEvent = PerformanceStore.load(store).findEvent(event.id());

        assertEquals("Start Seating", loadedEvent.runOfShow().get(0).valueAt(RunOfShowEntry.EVENT));
        assertEquals("15", loadedEvent.runOfShow().get(0).valueAt(RunOfShowEntry.DURATION_MINUTES));
        assertEquals("Standard Puja", loadedEvent.runOfShow().get(1).valueAt(RunOfShowEntry.EVENT));
        assertEquals("2:30 PM", loadedEvent.runOfShow().get(1).valueAt(RunOfShowEntry.START_TIME));
        assertEquals("Samhitha + Akka", loadedEvent.runOfShow().get(1).valueAt(RunOfShowEntry.PERSON));
        assertEquals(12, loadedEvent.runOfShowColumns().size());
        assertEquals("Lighting Cue", loadedEvent.runOfShowColumns().get(cueColumn));
        assertEquals("Warm white", loadedEvent.runOfShow().get(1).valueAt(cueColumn));
    }
}
