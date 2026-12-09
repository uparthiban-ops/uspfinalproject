package edu.guilford;

import java.time.Duration;
import java.time.LocalDateTime;

/** Time remaining until a performance, with a display state appropriate to its timing. */
public record PerformanceCountdown(State state, long days, long hours, long minutes, String label) {
    public enum State { UPCOMING, TODAY, SHOW_STARTED, PAST }

    public static PerformanceCountdown forEvent(PerformanceEvent event, LocalDateTime now) {
        // Completed or past events take precedence over countdown calculations.
        if (event.status() == PerformanceStatus.COMPLETED
                || now.toLocalDate().isAfter(event.date())) {
            return new PerformanceCountdown(State.PAST, 0, 0, 0, "Past performance");
        }
        if (event.showTime() == null && now.toLocalDate().equals(event.date())) {
            return new PerformanceCountdown(State.TODAY, 0, 0, 0, "Today · show time not set");
        }
        LocalDateTime start = event.date().atTime(event.showTime() == null
                ? java.time.LocalTime.MIDNIGHT : event.showTime());
        if (!now.isBefore(start)) {
            return new PerformanceCountdown(State.SHOW_STARTED, 0, 0, 0, "Show started");
        }
        Duration remaining = Duration.between(now, start);
        long days = remaining.toDays();
        long hours = remaining.toHoursPart();
        long minutes = remaining.toMinutesPart();
        if (now.toLocalDate().equals(event.date())) {
            return new PerformanceCountdown(State.TODAY, days, remaining.toHours(), minutes,
                    "Today · " + remaining.toHours() + "h " + minutes + "m");
        }
        String label = remaining.toHours() < 24
                ? remaining.toHours() + "h " + minutes + "m"
                : days + "d " + hours + "h " + minutes + "m";
        return new PerformanceCountdown(State.UPCOMING, days, hours, minutes, label);
    }
}
