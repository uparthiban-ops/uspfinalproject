package edu.guilford;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.io.Serializable;

/** A costume, its individual packable pieces, and the margam items for which it is worn. */
public final class PerformanceCostume implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id = UUID.randomUUID().toString();
    private String name;
    private final List<CostumePiece> pieces = new ArrayList<>();
    private final List<String> margamItemIds = new ArrayList<>();

    public PerformanceCostume(String name) { setName(name); }

    public String id() { return id; }
    public String name() { return name; }
    public List<CostumePiece> pieces() { return List.copyOf(pieces); }
    public List<String> margamItemIds() { return List.copyOf(margamItemIds); }

    public void setName(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Costume name cannot be blank.");
        name = value.trim();
    }
    public CostumePiece addPiece(String name) {
        CostumePiece piece = new CostumePiece(name);
        pieces.add(piece);
        return piece;
    }
    public void removePiece(String id) {
        if (!pieces.removeIf(piece -> piece.id().equals(id))) throw new IllegalArgumentException("Costume piece was not found.");
    }
    public void setWornFor(List<String> itemIds) {
        margamItemIds.clear();
        margamItemIds.addAll(itemIds);
    }

    /** One independently tracked item that makes up a costume. */
    public static final class CostumePiece implements Serializable {
        private static final long serialVersionUID = 1L;
        private final String id = UUID.randomUUID().toString();
        private String name;
        private boolean packed;

        public CostumePiece(String name) { setName(name); }
        public String id() { return id; }
        public String name() { return name; }
        public boolean isPacked() { return packed; }
        public void setName(String value) {
            if (value == null || value.isBlank()) throw new IllegalArgumentException("Piece name cannot be blank.");
            name = Objects.requireNonNull(value).trim();
        }
        public void setPacked(boolean value) { packed = value; }
    }
}
