package edu.guilford;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.io.Serializable;

/** Reusable, ordered checklist recipe copied into each event of a given type. */
public final class ChecklistTemplate implements Serializable {
    private static final long serialVersionUID = 1L;
    private final PerformanceEventType eventType;
    private final List<ChecklistTemplateItem> items = new ArrayList<>();

    public ChecklistTemplate(PerformanceEventType eventType) {
        this.eventType = Objects.requireNonNull(eventType);
    }

    public PerformanceEventType eventType() { return eventType; }

    public List<ChecklistTemplateItem> items() {
        return items.stream().sorted(Comparator.comparingInt(ChecklistTemplateItem::sortOrder)).toList();
    }

    public ChecklistTemplateItem addItem(String title, ChecklistCategory category, int offsetDays) {
        ChecklistTemplateItem item = new ChecklistTemplateItem(title, category, offsetDays, items.size());
        items.add(item);
        return item;
    }

    public void removeItem(String id) {
        if (!items.removeIf(item -> item.id().equals(id))) {
            throw new IllegalArgumentException("Template item was not found.");
        }
        normalizeOrder();
    }

    public void moveItem(String id, int newIndex) {
        List<ChecklistTemplateItem> ordered = new ArrayList<>(items());
        if (newIndex < 0 || newIndex >= ordered.size()) {
            throw new IndexOutOfBoundsException("Template item position is out of range.");
        }
        ChecklistTemplateItem item = ordered.stream().filter(value -> value.id().equals(id))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Template item was not found."));
        ordered.remove(item);
        ordered.add(newIndex, item);
        items.clear();
        items.addAll(ordered);
        normalizeOrder();
    }

    List<ChecklistItem> createChecklistCopy() {
        // Events receive independent task objects so later template edits do not rewrite existing plans.
        List<ChecklistItem> copy = new ArrayList<>();
        for (ChecklistTemplateItem item : items()) {
            copy.add(new ChecklistItem(item.title(), item.category(), item.dueOffsetDays(), item.sortOrder()));
        }
        return copy;
    }

    private void normalizeOrder() {
        List<ChecklistTemplateItem> ordered = new ArrayList<>(items());
        for (int i = 0; i < ordered.size(); i++) {
            ordered.get(i).setSortOrder(i);
        }
    }
}
