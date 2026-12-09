package edu.guilford;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

/** A rule that creates practice items on selected weekdays starting from a chosen date. */
public record RecurringPractice(String title, PracticeType type, String speed,
                                int repetitionGoal, LocalDate startsOn, Set<DayOfWeek> days) {
    public RecurringPractice {
        if (title.isBlank() || speed.isBlank() || repetitionGoal < 1 || days.isEmpty()) {
            throw new IllegalArgumentException("Recurring practice needs a title, speed, goal, and weekdays.");
        }
        days = Set.copyOf(days);
    }
}
