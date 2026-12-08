package edu.guilford;

import java.util.Objects;
import java.util.UUID;
import java.io.Serializable;

public final class ChecklistTemplateItem implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id;
    private String title;
    private ChecklistCategory category;
    private int dueOffsetDays;
    private int sortOrder;

    public ChecklistTemplateItem(String title, ChecklistCategory category, int dueOffsetDays, int sortOrder) {
        this(UUID.randomUUID().toString(), title, category, dueOffsetDays, sortOrder);
    }

    ChecklistTemplateItem(String id, String title, ChecklistCategory category, int dueOffsetDays, int sortOrder) {
        this.id = Objects.requireNonNull(id, "id");
        setTitle(title);
        this.category = Objects.requireNonNull(category, "category");
        this.dueOffsetDays = dueOffsetDays;
        this.sortOrder = sortOrder;
    }

    public String id() { return id; }
    public String title() { return title; }
    public ChecklistCategory category() { return category; }
    public int dueOffsetDays() { return dueOffsetDays; }
    public int sortOrder() { return sortOrder; }

    public void setTitle(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Template item title cannot be blank.");
        }
        title = value.trim();
    }

    public void setCategory(ChecklistCategory value) { category = Objects.requireNonNull(value); }
    public void setDueOffsetDays(int value) { dueOffsetDays = value; }
    public void setSortOrder(int value) { sortOrder = value; }

    ChecklistTemplateItem copy() {
        return new ChecklistTemplateItem(id, title, category, dueOffsetDays, sortOrder);
    }
}
