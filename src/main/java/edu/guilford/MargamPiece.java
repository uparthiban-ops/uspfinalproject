package edu.guilford;

import java.time.Duration;
import java.util.Objects;
import java.util.UUID;
import java.io.Serializable;

/** One dance item in a performance's ordered margam, including duration and costume link. */
public final class MargamPiece implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id = UUID.randomUUID().toString();
    private String name;
    private String raga;
    private String tala;
    private Duration duration;
    private String costumeId;
    private int order;

    public MargamPiece(String name, String raga, String tala, Duration duration, String costumeId, int order) {
        setName(name);
        this.raga = Objects.requireNonNullElse(raga, "");
        this.tala = Objects.requireNonNullElse(tala, "");
        setDuration(duration);
        this.costumeId = Objects.requireNonNullElse(costumeId, "");
        this.order = order;
    }
    public String id() { return id; }
    public String name() { return name; }
    public String raga() { return raga; }
    public String tala() { return tala; }
    public Duration duration() { return duration; }
    public String costumeId() { return costumeId; }
    public int order() { return order; }
    public void setName(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Margam piece name cannot be blank.");
        name = value.trim();
    }
    public void setRaga(String value) { raga = Objects.requireNonNullElse(value, ""); }
    public void setTala(String value) { tala = Objects.requireNonNullElse(value, ""); }
    public void setDuration(Duration value) {
        if (value == null || value.isNegative()) throw new IllegalArgumentException("Duration cannot be negative.");
        duration = value;
    }
    public void setCostumeId(String value) { costumeId = Objects.requireNonNullElse(value, ""); }
    public void setOrder(int value) { order = value; }
}
