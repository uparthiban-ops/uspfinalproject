package edu.guilford;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/** Legacy serialized logistics record retained so older performance files can be migrated. */
public final class LogisticsItem implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id = UUID.randomUUID().toString();
    private String item;
    private String person;
    private boolean done;

    public LogisticsItem(String item, String person) {
        setItem(item);
        setPerson(person);
    }

    public String id() { return id; }
    public String item() { return item; }
    public String person() { return Objects.requireNonNullElse(person, ""); }
    public boolean isDone() { return done; }
    public void setItem(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Logistics item cannot be blank.");
        }
        item = value.trim();
    }
    public void setPerson(String value) { person = Objects.requireNonNullElse(value, "").trim(); }
    public void setDone(boolean value) { done = value; }
}
