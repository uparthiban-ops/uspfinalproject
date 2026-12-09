package edu.guilford;

import java.time.LocalDate;
import java.time.LocalTime;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.io.Serializable;

/** Aggregate data for one performance, including its checklists, schedule, costumes, and reflection. */
public final class PerformanceEvent implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id = UUID.randomUUID().toString();
    private String title;
    private final PerformanceEventType eventType;
    private LocalDate date;
    private LocalTime callTime;
    private LocalTime showTime;
    private String venue;
    private String notes;
    private PerformanceStatus status = PerformanceStatus.UPCOMING;
    private final List<ChecklistItem> checklist = new ArrayList<>();
    private final List<PerformanceCostume> costumes = new ArrayList<>();
    private final List<JewelryItem> jewelry = new ArrayList<>();
    private final List<MargamPiece> margamOrder = new ArrayList<>();
    private final List<String> musicBackups = new ArrayList<>();
    private final List<String> logistics = new ArrayList<>();
    private List<LogisticsItem> logisticsChecklist = new ArrayList<>();
    private List<RunOfShowEntry> runOfShow = new ArrayList<>();
    private List<String> runOfShowColumns = new ArrayList<>(RunOfShowEntry.COLUMN_NAMES);
    private final PerformanceReflection reflection = new PerformanceReflection();

    PerformanceEvent(String title, PerformanceEventType eventType, LocalDate date, LocalTime callTime,
                     LocalTime showTime, String venue, String notes, List<ChecklistItem> checklist) {
        setTitle(title);
        this.eventType = Objects.requireNonNull(eventType);
        setDate(date);
        this.callTime = callTime;
        this.showTime = showTime;
        this.venue = Objects.requireNonNullElse(venue, "");
        this.notes = Objects.requireNonNullElse(notes, "");
        this.checklist.addAll(checklist);
    }

    public String id() { return id; }
    public String title() { return title; }
    public PerformanceEventType eventType() { return eventType; }
    public LocalDate date() { return date; }
    public LocalTime callTime() { return callTime; }
    public LocalTime showTime() { return showTime; }
    public String venue() { return venue; }
    public String notes() { return notes; }
    public PerformanceStatus status() { return status; }
    public List<ChecklistItem> checklist() {
        // Present open tasks first, while preserving the explicit user-defined order within each group.
        return checklist.stream().sorted(Comparator.comparing(ChecklistItem::isDone)
                .thenComparingInt(ChecklistItem::sortOrder)).toList();
    }
    public List<PerformanceCostume> costumes() { return List.copyOf(costumes); }
    public List<JewelryItem> jewelry() { return List.copyOf(jewelry); }
    public List<MargamPiece> margamOrder() {
        return margamOrder.stream().sorted(Comparator.comparingInt(MargamPiece::order)).toList();
    }
    public List<RunOfShowEntry> runOfShow() { return List.copyOf(runOfShow); }
    public List<String> runOfShowColumns() { return List.copyOf(runOfShowColumns); }
    public List<String> musicBackups() { return List.copyOf(musicBackups); }
    public List<String> logistics() {
        return logisticsChecklist().stream()
                .map(ChecklistItem::title).toList();
    }
    public List<ChecklistItem> logisticsChecklist() {
        return checklist().stream()
                .filter(item -> item.category() == ChecklistCategory.LOGISTICS).toList();
    }
    public PerformanceReflection reflection() { return reflection; }

    public void setTitle(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Event title cannot be blank.");
        title = value.trim();
    }
    public void setDate(LocalDate value) { date = Objects.requireNonNull(value, "date"); }
    public void setCallTime(LocalTime value) { callTime = value; }
    public void setShowTime(LocalTime value) { showTime = value; }
    public void setVenue(String value) { venue = Objects.requireNonNullElse(value, ""); }
    public void setNotes(String value) { notes = Objects.requireNonNullElse(value, ""); }
    public void setStatus(PerformanceStatus value) { status = Objects.requireNonNull(value); }
    public void addChecklistItem(ChecklistItem item) { checklist.add(Objects.requireNonNull(item)); }
    public void removeChecklistItem(String id) {
        if (!checklist.removeIf(item -> item.id().equals(id))) throw new IllegalArgumentException("Checklist item was not found.");
    }
    public RunOfShowEntry addRunOfShowEntry() {
        RunOfShowEntry entry = new RunOfShowEntry(runOfShowColumns.size());
        runOfShow.add(entry);
        return entry;
    }
    public int addRunOfShowColumn(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Run-of-show column name cannot be blank.");
        }
        String normalizedName = name.trim();
        if (runOfShowColumns.stream().anyMatch(existing ->
                existing.equalsIgnoreCase(normalizedName))) {
            throw new IllegalArgumentException("A run-of-show column with that name already exists.");
        }
        int index = runOfShowColumns.size();
        runOfShowColumns.add(normalizedName);
        runOfShow.forEach(RunOfShowEntry::addColumn);
        return index;
    }
    public void removeRunOfShowColumn(int index) {
        if (runOfShowColumns.size() <= 1) {
            throw new IllegalStateException("The Run of Show must have at least one column.");
        }
        runOfShowColumns.remove(index);
        runOfShow.forEach(entry -> entry.removeColumn(index));
    }
    public void removeRunOfShowEntry(int index) {
        runOfShow.remove(index);
    }
    public void moveRunOfShowEntry(int fromIndex, int toIndex) {
        if (fromIndex < 0 || fromIndex >= runOfShow.size()
                || toIndex < 0 || toIndex >= runOfShow.size()) {
            throw new IndexOutOfBoundsException("Run-of-show position is out of range.");
        }
        RunOfShowEntry entry = runOfShow.remove(fromIndex);
        runOfShow.add(toIndex, entry);
    }
    public PerformanceCostume addCostume(String name) {
        PerformanceCostume costume = new PerformanceCostume(name);
        costumes.add(costume);
        return costume;
    }
    public void removeCostume(String id) {
        if (!costumes.removeIf(costume -> costume.id().equals(id))) throw new IllegalArgumentException("Costume was not found.");
        margamOrder.stream().filter(piece -> piece.costumeId().equals(id)).forEach(piece -> piece.setCostumeId(""));
    }
    public JewelryItem addJewelry(String name, int quantity, String notes) {
        JewelryItem item = new JewelryItem(name, quantity, false, notes);
        jewelry.add(item);
        return item;
    }
    public void removeJewelry(String id) {
        if (!jewelry.removeIf(item -> item.id().equals(id))) throw new IllegalArgumentException("Jewelry item was not found.");
    }
    public MargamPiece addMargamPiece(String name, String raga, String tala,
                                      java.time.Duration duration, String costumeId) {
        MargamPiece piece = new MargamPiece(name, raga, tala, duration, costumeId, margamOrder.size());
        margamOrder.add(piece);
        return piece;
    }
    public void removeMargamPiece(String id) {
        if (!margamOrder.removeIf(piece -> piece.id().equals(id)))
            throw new IllegalArgumentException("Margam item was not found.");
        for (PerformanceCostume costume : costumes) {
            costume.setWornFor(costume.margamItemIds().stream()
                    .filter(itemId -> !itemId.equals(id)).toList());
        }
        normalizeMargamOrder();
    }
    public void moveMargamPiece(String id, int newIndex) {
        // Reorder from the current visible sequence, then normalize indexes so the move persists.
        List<MargamPiece> ordered = new ArrayList<>(margamOrder());
        if (newIndex < 0 || newIndex >= ordered.size()) throw new IndexOutOfBoundsException("Margam position is out of range.");
        MargamPiece piece = ordered.stream().filter(value -> value.id().equals(id))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Margam item was not found."));
        ordered.remove(piece);
        ordered.add(newIndex, piece);
        margamOrder.clear();
        margamOrder.addAll(ordered);
        normalizeMargamOrder();
    }
    public void addMusicBackup(String path) {
        if (path == null || path.isBlank()) throw new IllegalArgumentException("Music file path cannot be blank.");
        musicBackups.add(path);
    }
    public void removeMusicBackup(String path) { musicBackups.remove(path); }
    public ChecklistItem addLogistics(String item) {
        return addLogistics(item, "");
    }
    public ChecklistItem addLogistics(String item, String person) {
        ChecklistItem logisticsItem = new ChecklistItem(item, ChecklistCategory.LOGISTICS, 0, checklist.size());
        logisticsItem.setResponsiblePerson(person);
        checklist.add(logisticsItem);
        return logisticsItem;
    }
    public void removeLogisticsItem(String id) {
        removeChecklistItem(id);
    }
    public void removeLogistics(String item) {
        checklist.stream().filter(value -> value.category() == ChecklistCategory.LOGISTICS
                        && value.title().equals(item))
                .findFirst().ifPresent(value -> checklist.remove(value));
    }
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        // Migrate older serialized logistics-only fields into the shared checklist representation.
        input.defaultReadObject();
        if (logisticsChecklist == null) {
            logisticsChecklist = new ArrayList<>();
        }
        if (runOfShow == null) {
            runOfShow = new ArrayList<>();
        }
        if (runOfShowColumns == null || runOfShowColumns.isEmpty()) {
            runOfShowColumns = new ArrayList<>(RunOfShowEntry.COLUMN_NAMES);
        } else {
            runOfShowColumns = new ArrayList<>(runOfShowColumns);
        }
        runOfShow.forEach(entry -> entry.ensureColumnCount(runOfShowColumns.size()));
        for (LogisticsItem oldItem : new ArrayList<>(logisticsChecklist)) {
            ChecklistItem item = new ChecklistItem(oldItem.item(), ChecklistCategory.LOGISTICS,
                    0, checklist.size());
            item.setResponsiblePerson(oldItem.person());
            item.setDone(oldItem.isDone());
            checklist.add(item);
        }
        logisticsChecklist.clear();
        if (logistics != null && !logistics.isEmpty()) {
            logistics.stream().map(item -> {
                ChecklistItem checklistItem = new ChecklistItem(item, ChecklistCategory.LOGISTICS,
                        0, checklist.size());
                checklistItem.setResponsiblePerson("");
                return checklistItem;
            }).forEach(checklist::add);
            logistics.clear();
        }
    }
    public int totalCostumePieces() {
        return costumes.stream().mapToInt(costume -> costume.pieces().size()).sum();
    }
    public int packedCostumePieces() {
        return costumes.stream().flatMap(costume -> costume.pieces().stream())
                .mapToInt(piece -> piece.isPacked() ? 1 : 0).sum();
    }
    public DurationTotal estimatedRuntime() {
        // Runtime is the sum of all piece durations, independent of display formatting.
        long seconds = margamOrder().stream().mapToLong(piece -> piece.duration().toSeconds()).sum();
        return new DurationTotal(seconds / 60, seconds % 60);
    }

    private void normalizeMargamOrder() {
        for (int i = 0; i < margamOrder.size(); i++) margamOrder.get(i).setOrder(i);
    }

    public record DurationTotal(long minutes, long seconds) {
        @Override public String toString() { return minutes + " min " + seconds + " sec"; }
    }
}
