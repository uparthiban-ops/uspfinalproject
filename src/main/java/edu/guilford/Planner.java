package edu.guilford;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Stores practice tasks and recurrence rules, including exceptions for edited occurrences. */
public final class Planner {
    private final Path dataFile;
    private final List<PracticeItem> items = new ArrayList<>();
    private final List<RecurringPractice> recurringPractices = new ArrayList<>();
    private final Set<RecurringOccurrence> recurrenceExceptions = new HashSet<>();

    private record RecurringOccurrence(RecurringPractice recurrence, LocalDate date) { }

    public Planner(Path dataFile) {
        this.dataFile = dataFile;
    }

    public void load() throws IOException {
        // Read typed rows from the text store and report malformed records with their line numbers.
        if (!Files.exists(dataFile)) {
            return;
        }
        List<String> lines = Files.readAllLines(dataFile, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String[] fields = lines.get(i).split("\\|", -1);
            try {
                if (fields[0].equals("I") && fields.length == 7) {
                    items.add(new PracticeItem(decode(fields[1]), PracticeType.valueOf(fields[2]),
                            LocalDate.parse(fields[3]), decode(fields[4]),
                            Integer.parseInt(fields[5]), Boolean.parseBoolean(fields[6])));
                } else if (fields[0].equals("R") && fields.length == 7) {
                    recurringPractices.add(readRecurrence(fields));
                } else if (fields[0].equals("X") && fields.length == 8) {
                    RecurringPractice recurrence = readRecurrence(fields);
                    recurrenceExceptions.add(new RecurringOccurrence(recurrence,
                            LocalDate.parse(fields[7])));
                } else {
                    throw new IllegalArgumentException("Unrecognized data row");
                }
            } catch (IllegalArgumentException e) {
                throw new IOException("Invalid planner data on line " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
    }

    public void save() throws IOException {
        // Encode user-entered text so separators cannot corrupt the line-based record format.
        List<String> lines = new ArrayList<>();
        for (PracticeItem item : items) {
            lines.add(String.join("|", "I", encode(item.title()), item.type().name(),
                    item.date().toString(), encode(item.speed()),
                    Integer.toString(item.repetitionGoal()), Boolean.toString(item.completed())));
        }
        for (RecurringPractice rule : recurringPractices) {
            lines.add(serializeRecurrence("R", rule));
        }
        for (RecurringOccurrence exception : recurrenceExceptions) {
            lines.add(serializeRecurrence("X", exception.recurrence()) + "|"
                    + exception.date());
        }
        Files.write(dataFile, lines, StandardCharsets.UTF_8);
    }

    public void addItem(PracticeItem item) {
        items.add(item);
    }

    public void addRecurrence(RecurringPractice recurrence) {
        recurringPractices.add(recurrence);
    }

    public PracticeItem updateItem(PracticeItem item, PracticeItem updatedItem) {
        int index = items.indexOf(item);
        if (index < 0) {
            throw new IllegalStateException("The selected practice item is no longer in the plan.");
        }
        // Preserve the edit as a one-off exception instead of regenerating the original occurrence.
        excludeRecurringOccurrence(item);
        PracticeItem savedItem = updatedItem.withCompleted(item.completed());
        items.set(index, savedItem);
        return savedItem;
    }

    public void removeItem(PracticeItem item) {
        int index = items.indexOf(item);
        if (index < 0) {
            throw new IllegalStateException("The selected practice item is no longer in the plan.");
        }
        excludeRecurringOccurrence(item);
        items.remove(index);
    }

    public void setCompleted(PracticeItem item, boolean completed) {
        int index = items.indexOf(item);
        if (index < 0) {
            throw new IllegalStateException("The selected practice item is no longer in the plan.");
        }
        items.set(index, item.withCompleted(completed));
    }

    public List<PracticeItem> itemsOn(LocalDate date) {
        return items.stream().filter(item -> item.date().equals(date)).toList();
    }

    public List<PracticeItem> items() {
        return List.copyOf(items);
    }

    public void materializeRecurringThrough(LocalDate endDate) {
        // Expand each rule through the requested date while skipping exceptions and duplicates.
        for (RecurringPractice recurrence : recurringPractices) {
            LocalDate date = recurrence.startsOn();
            while (!date.isAfter(endDate)) {
                if (recurrence.days().contains(date.getDayOfWeek())) {
                    PracticeItem occurrence = new PracticeItem(recurrence.title(), recurrence.type(),
                            date, recurrence.speed(), recurrence.repetitionGoal(), false);
                    boolean excluded = recurrenceExceptions.contains(new RecurringOccurrence(recurrence, date));
                    boolean alreadyScheduled = !excluded && items.stream().anyMatch(item ->
                            item.title().equals(occurrence.title())
                                    && item.type() == occurrence.type()
                                    && item.date().equals(occurrence.date())
                                    && item.speed().equals(occurrence.speed())
                                    && item.repetitionGoal() == occurrence.repetitionGoal());
                    if (!excluded && !alreadyScheduled) {
                        items.add(occurrence);
                    }
                }
                date = date.plusDays(1);
            }
        }
    }

    private void excludeRecurringOccurrence(PracticeItem item) {
        for (RecurringPractice recurrence : recurringPractices) {
            if (recurrence.title().equals(item.title())
                    && recurrence.type() == item.type()
                    && recurrence.speed().equals(item.speed())
                    && recurrence.repetitionGoal() == item.repetitionGoal()
                    && !item.date().isBefore(recurrence.startsOn())
                    && recurrence.days().contains(item.date().getDayOfWeek())) {
                recurrenceExceptions.add(new RecurringOccurrence(recurrence, item.date()));
            }
        }
    }

    private static RecurringPractice readRecurrence(String[] fields) {
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        for (String day : fields[6].split(",")) {
            days.add(DayOfWeek.valueOf(day));
        }
        return new RecurringPractice(decode(fields[1]), PracticeType.valueOf(fields[2]),
                decode(fields[3]), Integer.parseInt(fields[4]), LocalDate.parse(fields[5]), days);
    }

    private static String serializeRecurrence(String recordType, RecurringPractice recurrence) {
        String days = recurrence.days().stream().sorted()
                .map(DayOfWeek::name).reduce((left, right) -> left + "," + right).orElse("");
        return String.join("|", recordType, encode(recurrence.title()), recurrence.type().name(),
                encode(recurrence.speed()), Integer.toString(recurrence.repetitionGoal()),
                recurrence.startsOn().toString(), days);
    }

    private static String encode(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String value) {
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }
}
