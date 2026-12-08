package edu.guilford;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.io.Serializable;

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
        return checklist.stream().sorted(Comparator.comparing(ChecklistItem::isDone)
                .thenComparingInt(ChecklistItem::sortOrder)).toList();
    }
    public List<PerformanceCostume> costumes() { return List.copyOf(costumes); }
    public List<JewelryItem> jewelry() { return List.copyOf(jewelry); }
    public List<MargamPiece> margamOrder() {
        return margamOrder.stream().sorted(Comparator.comparingInt(MargamPiece::order)).toList();
    }
    public List<String> musicBackups() { return List.copyOf(musicBackups); }
    public List<String> logistics() { return List.copyOf(logistics); }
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
    public void addLogistics(String item) {
        if (item == null || item.isBlank()) throw new IllegalArgumentException("Logistics item cannot be blank.");
        logistics.add(item.trim());
    }
    public void removeLogistics(String item) { logistics.remove(item); }
    public int totalCostumePieces() {
        return costumes.stream().mapToInt(costume -> costume.pieces().size()).sum();
    }
    public int packedCostumePieces() {
        return costumes.stream().flatMap(costume -> costume.pieces().stream())
                .mapToInt(piece -> piece.isPacked() ? 1 : 0).sum();
    }
    public DurationTotal estimatedRuntime() {
        long seconds = margamOrder().stream().mapToLong(piece -> piece.duration().toSeconds()).sum();
        return new DurationTotal(seconds / 60, seconds % 60);
    }

    private void normalizeMargamOrder() {
        List<MargamPiece> ordered = new ArrayList<>(margamOrder());
        for (int i = 0; i < ordered.size(); i++) ordered.get(i).setOrder(i);
    }

    public record DurationTotal(long minutes, long seconds) {
        @Override public String toString() { return minutes + " min " + seconds + " sec"; }
    }
}
