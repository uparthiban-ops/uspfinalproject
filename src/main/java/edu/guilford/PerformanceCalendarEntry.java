package edu.guilford;

import java.time.LocalDate;
import java.time.LocalTime;

public record PerformanceCalendarEntry(String id, String eventId, LocalDate date, LocalTime time,
                                       String title, EntryType type, boolean overdue, boolean completed) {
    public enum EntryType { PERFORMANCE, CHECKLIST }
}
