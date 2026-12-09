package edu.guilford;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/** A saved task belonging to a performance, including its deadline and assignment details. */
public final class ChecklistItem implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id;
    private String title;
    private ChecklistCategory category;
    private boolean done;
    private int dueOffsetDays;
    private LocalTime dueTime;
    private String notes;
    private String assigneeName = "";
    private String assigneeEmail = "";
    private String responsiblePerson = "";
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
    public String assigneeName() { return Objects.requireNonNullElse(assigneeName, ""); }
    public String assigneeEmail() { return Objects.requireNonNullElse(assigneeEmail, ""); }
    public String responsiblePerson() { return Objects.requireNonNullElse(responsiblePerson, ""); }
    public int sortOrder() { return sortOrder; }
    public LocalDate dueDate(LocalDate eventDate) { return eventDate.plusDays(dueOffsetDays); }

    public void setDueDate(LocalDate eventDate, LocalDate dueDate) {
        // Store dates relative to the performance so changing the event date shifts its tasks with it.
        Objects.requireNonNull(eventDate, "eventDate");
        Objects.requireNonNull(dueDate, "dueDate");
        long offset = ChronoUnit.DAYS.between(eventDate, dueDate);
        if (offset < Integer.MIN_VALUE || offset > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Due date is too far from the performance date.");
        }
        dueOffsetDays = (int) offset;
    }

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
    public void setResponsiblePerson(String value) {
        responsiblePerson = Objects.requireNonNullElse(value, "").trim();
    }
    public void setAssignee(String name, String email) {
        // Assignment is either fully specified or fully empty, avoiding half-configured email tasks.
        String normalizedName = Objects.requireNonNullElse(name, "").trim();
        String normalizedEmail = Objects.requireNonNullElse(email, "").trim();
        if (normalizedName.isEmpty() != normalizedEmail.isEmpty()) {
            throw new IllegalArgumentException("Enter both the assignee name and email address.");
        }
        if (!normalizedEmail.isEmpty()
                && !normalizedEmail.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new IllegalArgumentException("Enter a valid assignee email address.");
        }
        assigneeName = normalizedName;
        assigneeEmail = normalizedEmail;
    }
    public void setSortOrder(int value) { sortOrder = value; }

}
