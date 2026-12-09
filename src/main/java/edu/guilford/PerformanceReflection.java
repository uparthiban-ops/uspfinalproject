package edu.guilford;

import java.util.Objects;
import java.io.Serializable;

/** Post-performance notes used to capture feedback, issues, and improvements for next time. */
public final class PerformanceReflection implements Serializable {
    private static final long serialVersionUID = 1L;
    private int rating;
    private String wentWell = "";
    private String improve = "";
    private String costumeJewelryIssues = "";
    private String musicTechIssues = "";
    private String feedback = "";
    private String nextTime = "";
    private String mediaNotes = "";

    public int rating() { return rating; }
    public String wentWell() { return wentWell; }
    public String improve() { return improve; }
    public String costumeJewelryIssues() { return costumeJewelryIssues; }
    public String musicTechIssues() { return musicTechIssues; }
    public String feedback() { return feedback; }
    public String nextTime() { return nextTime; }
    public String mediaNotes() { return mediaNotes; }
    public void setRating(int value) {
        if (value < 0 || value > 5) throw new IllegalArgumentException("Rating must be between 1 and 5, or 0 for not rated.");
        rating = value;
    }
    public void setWentWell(String v) { wentWell = text(v); }
    public void setImprove(String v) { improve = text(v); }
    public void setCostumeJewelryIssues(String v) { costumeJewelryIssues = text(v); }
    public void setMusicTechIssues(String v) { musicTechIssues = text(v); }
    public void setFeedback(String v) { feedback = text(v); }
    public void setNextTime(String v) { nextTime = text(v); }
    public void setMediaNotes(String v) { mediaNotes = text(v); }
    private static String text(String value) { return Objects.requireNonNullElse(value, ""); }
}
