package edu.guilford;

import java.util.Objects;
import java.util.UUID;
import java.io.Serializable;

/** A named piece of performance jewelry with packing state and quantity. */
public final class JewelryItem implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id = UUID.randomUUID().toString();
    private String name;
    private int quantity;
    private boolean packed;
    private String notes;

    public JewelryItem(String name, int quantity, boolean packed, String notes) {
        setName(name);
        setQuantity(quantity);
        this.packed = packed;
        this.notes = Objects.requireNonNullElse(notes, "");
    }

    public String id() { return id; }
    public String name() { return name; }
    public int quantity() { return quantity; }
    public boolean isPacked() { return packed; }
    public String notes() { return notes; }
    public void setName(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Jewelry name cannot be blank.");
        name = value.trim();
    }
    public void setQuantity(int value) {
        if (value < 1) throw new IllegalArgumentException("Jewelry quantity must be positive.");
        quantity = value;
    }
    public void setPacked(boolean value) { packed = value; }
    public void setNotes(String value) { notes = Objects.requireNonNullElse(value, ""); }
}
