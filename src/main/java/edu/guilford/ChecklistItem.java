package edu.guilford;

import java.time.LocalDate;
import java.time.LocalTime;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public final class ChecklistItem implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id;
    private String title;
    private ChecklistCategory category;
    private boolean done;
    private int dueOffsetDays;
    private LocalTime dueTime;
    private String notes;
    private int sortOrder;

    public ChecklistItem(String title, ChecklistCategory category, int dueOffsetDays, int sortOrder) {
        this(UUID.randomUUID().toString(), title, category, false, dueOffsetDays, null, "", sortOrder);
    }

    ChecklistItem(String id, String title, ChecklistCategory category, boolean done,
                  int dueOffsetDays, LocalTime dueTime, String notes, int sortOrder) {
        this.id = Objects.requireNonNull(id, "id");
        setTitle(title);
        this.category = Objects.requireNonNull(category, "category");
        this.done = done;
        this.dueOffsetDays = dueOffsetDays;
        this.dueTime = dueTime;
        this.notes = Objects.requireNonNullElse(notes, "");
        this.sortOrder = sortOrder;
    }

    public String id() { return id; }
    public String title() { return title; }
    public ChecklistCategory category() { return category; }
    public boolean isDone() { return done; }
    public int dueOffsetDays() { return dueOffsetDays; }
    public LocalTime dueTime() { return dueTime; }
    public String notes() { return notes; }
    public int sortOrder() { return sortOrder; }
    public LocalDate dueDate(LocalDate eventDate) { return eventDate.plusDays(dueOffsetDays); }

    public void setTitle(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Checklist item title cannot be blank.");
        }
        title = value.trim();
    }

    public void setCategory(ChecklistCategory value) { category = Objects.requireNonNull(value); }
    public void setDone(boolean value) { done = value; }
    public void setDueOffsetDays(int value) { dueOffsetDays = value; }
    public void setDueTime(LocalTime value) { dueTime = value; }
    public void setNotes(String value) { notes = Objects.requireNonNullElse(value, ""); }
    public void setSortOrder(int value) { sortOrder = value; }

    ChecklistItem copy() {
        return new ChecklistItem(id, title, category, done, dueOffsetDays, dueTime, notes, sortOrder);
    }
}
