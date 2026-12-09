package edu.guilford;

import java.time.LocalDate;
import java.time.LocalTime;

/** Calendar-ready view of either a performance date or one checklist deadline. */
public record PerformanceCalendarEntry(String id, String eventId, LocalDate date, LocalTime time,
                                       String title, EntryType type, boolean overdue, boolean completed) {
    public enum EntryType { PERFORMANCE, CHECKLIST }
}
