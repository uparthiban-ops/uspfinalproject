package edu.guilford;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Coordinates events, event-type templates, calendar queries, and progress calculations. */
public final class PerformanceManager implements Serializable {
    private static final long serialVersionUID = 1L;
    private final Map<PerformanceEventType, ChecklistTemplate> templates =
            new EnumMap<>(PerformanceEventType.class);
    private final List<PerformanceEvent> events = new ArrayList<>();

    public PerformanceManager() {
        for (PerformanceEventType type : PerformanceEventType.values()) {
            templates.put(type, defaultTemplate(type));
        }
    }

    public ChecklistTemplate template(PerformanceEventType type) {
        return Objects.requireNonNull(templates.get(type), "Unknown event type");
    }

    public List<PerformanceEvent> events() { return List.copyOf(events); }

    public PerformanceEvent createEvent(String title, PerformanceEventType type, LocalDate date,
                                        java.time.LocalTime callTime, java.time.LocalTime showTime,
                                        String venue, String notes) {
        PerformanceEvent event = new PerformanceEvent(title, type, date, callTime, showTime,
                venue, notes, template(type).createChecklistCopy());
        for (String item : defaultJewelry()) event.addJewelry(item, 1, "");
        events.add(event);
        return event;
    }

    public void removeEvent(String id) {
        if (!events.removeIf(event -> event.id().equals(id))) {
            throw new IllegalArgumentException("Performance event was not found.");
        }
    }

    public void markCompleted(String id, boolean completed) {
        findEvent(id).setStatus(completed ? PerformanceStatus.COMPLETED : PerformanceStatus.UPCOMING);
    }

    public PerformanceEvent findEvent(String id) {
        return events.stream().filter(event -> event.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Performance event was not found."));
    }

    public List<PerformanceCalendarEntry> getCalendarEntries(LocalDate startDate, LocalDate endDate) {
        // Convert both shows and their relative task deadlines into a single calendar feed.
        if (endDate.isBefore(startDate)) throw new IllegalArgumentException("Calendar end date precedes start date.");
        LocalDate today = LocalDate.now();
        List<PerformanceCalendarEntry> result = new ArrayList<>();
        for (PerformanceEvent event : events) {
            if (!event.date().isBefore(startDate) && !event.date().isAfter(endDate)) {
                result.add(new PerformanceCalendarEntry(event.id(), event.id(), event.date(), event.showTime(),
                        event.title(), PerformanceCalendarEntry.EntryType.PERFORMANCE, false,
                        event.status() == PerformanceStatus.COMPLETED));
            }
            for (ChecklistItem item : event.checklist()) {
                LocalDate dueDate = item.dueDate(event.date());
                if (!dueDate.isBefore(startDate) && !dueDate.isAfter(endDate)) {
                    result.add(new PerformanceCalendarEntry(item.id(), event.id(), dueDate, item.dueTime(),
                            item.title(), PerformanceCalendarEntry.EntryType.CHECKLIST,
                            !item.isDone() && isOverdue(item, dueDate, today), item.isDone()));
                }
            }
        }
        return List.copyOf(result);
    }

    private static boolean isOverdue(ChecklistItem item, LocalDate dueDate, LocalDate today) {
        return dueDate.isBefore(today) || (dueDate.equals(today) && item.dueTime() != null
                && item.dueTime().isBefore(LocalTime.now()));
    }

    public PerformanceCountdown countdown(PerformanceEvent event, LocalDateTime now) {
        return PerformanceCountdown.forEvent(event, now);
    }

    public int checklistProgress(PerformanceEvent event) {
        int total = event.checklist().size();
        if (total == 0) return 100;
        int done = (int) event.checklist().stream().filter(ChecklistItem::isDone).count();
        return (int) Math.round(done * 100.0 / total);
    }

    public long itemsDueThisWeek(PerformanceEvent event, LocalDate today) {
        return event.checklist().stream().filter(item -> !item.isDone())
                .filter(item -> !item.dueDate(event.date()).isBefore(today)
                        && item.dueDate(event.date()).isBefore(today.plusDays(7)))
                .count();
    }

    private static ChecklistTemplate defaultTemplate(PerformanceEventType type) {
        // Seed practical preparation tasks at offsets measured in days from each event date.
        ChecklistTemplate template = new ChecklistTemplate(type);
        switch (type) {
            case ARANGETRAM -> {
                add(template, "Confirm venue and date", ChecklistCategory.LOGISTICS, -180);
                add(template, "Book photographer and videographer", ChecklistCategory.LOGISTICS, -150);
                add(template, "Choose margam and confirm with guru", ChecklistCategory.MARGAM_ORDER, -120);
                add(template, "Order performance jewelry", ChecklistCategory.JEWELRY, -120);
                add(template, "Inventory jewelry and confirm fit", ChecklistCategory.JEWELRY, -30);
                add(template, "Schedule costume fittings", ChecklistCategory.COSTUME, -90);
                add(template, "Confirm costume alterations and spare pins", ChecklistCategory.COSTUME, -21);
                add(template, "Send invitations", ChecklistCategory.LOGISTICS, -75);
                add(template, "Arrange family tickets and guest list", ChecklistCategory.LOGISTICS, -30);
                add(template, "Book makeup artist", ChecklistCategory.MAKEUP, -60);
                add(template, "Assemble makeup kit, alta, and touch-up supplies", ChecklistCategory.MAKEUP, -14);
                add(template, "Confirm flowers, bindi, and hair pins", ChecklistCategory.MAKEUP, -2);
                add(template, "Confirm music tracks and backups", ChecklistCategory.MUSIC_BACKUPS, -45);
                add(template, "Save tracks to phone, pen drive, and cloud", ChecklistCategory.MUSIC_BACKUPS, -14);
                add(template, "Print cue sheet and name music controller", ChecklistCategory.MUSIC_BACKUPS, -7);
                add(template, "Check chalanga condition", ChecklistCategory.CHALANGA, -30);
                add(template, "Test bells and pack spare ties", ChecklistCategory.CHALANGA, -2);
                add(template, "Confirm margam running order and runtime", ChecklistCategory.MARGAM_ORDER, -14);
                add(template, "Print day-of running order", ChecklistCategory.MARGAM_ORDER, -2);
                add(template, "Alterations and final fitting", ChecklistCategory.COSTUME, -21);
                add(template, "Confirm arrival transport and parking", ChecklistCategory.LOGISTICS, -14);
                add(template, "Plan food, water, and extra clothes", ChecklistCategory.LOGISTICS, -2);
                add(template, "Pack jewelry and makeup kit", ChecklistCategory.JEWELRY, -2);
                add(template, "Iron and pleat costumes", ChecklistCategory.COSTUME, -1);
                add(template, "Pack chalanga and sound backups", ChecklistCategory.CHALANGA, -1);
                add(template, "Sound check and venue walkthrough", ChecklistCategory.MUSIC_BACKUPS, 0);
                add(template, "Pack touch-up kit and flowers", ChecklistCategory.MAKEUP, 0);
                add(template, "Bring first aid kit and stage props", ChecklistCategory.LOGISTICS, 0);
            }
            case RECITAL, COMPETITION -> {
                add(template, "Confirm event details and venue", ChecklistCategory.LOGISTICS, -45);
                add(template, "Confirm margam order with guru", ChecklistCategory.MARGAM_ORDER, -35);
                add(template, "Finalize running order and piece durations", ChecklistCategory.MARGAM_ORDER, -14);
                add(template, "Schedule costume fitting", ChecklistCategory.COSTUME, -30);
                add(template, "Confirm alterations and safety pins", ChecklistCategory.COSTUME, -7);
                add(template, "Confirm jewelry and chalanga", ChecklistCategory.JEWELRY, -21);
                add(template, "Inventory and pack jewelry", ChecklistCategory.JEWELRY, -2);
                add(template, "Book makeup artist", ChecklistCategory.MAKEUP, -14);
                add(template, "Pack makeup, alta, and touch-up kit", ChecklistCategory.MAKEUP, -2);
                add(template, "Confirm flowers, bindi, and hair pins", ChecklistCategory.MAKEUP, -1);
                add(template, "Save primary and backup music tracks", ChecklistCategory.MUSIC_BACKUPS, -14);
                add(template, "Prepare phone, pen drive, and cloud copies", ChecklistCategory.MUSIC_BACKUPS, -7);
                add(template, "Print cue sheet and assign music controller", ChecklistCategory.MUSIC_BACKUPS, -2);
                add(template, "Test chalanga and spare ties", ChecklistCategory.CHALANGA, -2);
                add(template, "Check bells and pack spare chalanga ties", ChecklistCategory.CHALANGA, -7);
                add(template, "Arrange transport and parking", ChecklistCategory.LOGISTICS, -7);
                add(template, "Plan arrival, food, water, and extra clothes", ChecklistCategory.LOGISTICS, -2);
                add(template, "Check costume alterations", ChecklistCategory.COSTUME, -7);
                add(template, "Pack jewelry and makeup kit", ChecklistCategory.JEWELRY, -2);
                add(template, "Iron costume and test chalanga", ChecklistCategory.COSTUME, -1);
                add(template, "Sound check and venue walkthrough", ChecklistCategory.MUSIC_BACKUPS, 0);
                add(template, "Confirm sound check time with venue", ChecklistCategory.MUSIC_BACKUPS, -1);
                add(template, "Pack water and touch-up kit", ChecklistCategory.LOGISTICS, 0);
                add(template, "Pack first aid and stage props", ChecklistCategory.LOGISTICS, 0);
            }
            case CLASS_SHOW -> {
                add(template, "Confirm show time and venue", ChecklistCategory.LOGISTICS, -14);
                add(template, "Confirm margam order and costume", ChecklistCategory.MARGAM_ORDER, -10);
                add(template, "Check running order and estimate duration", ChecklistCategory.MARGAM_ORDER, -5);
                add(template, "Check costume fit and jewelry", ChecklistCategory.COSTUME, -7);
                add(template, "Prepare spare pins and iron costume", ChecklistCategory.COSTUME, -1);
                add(template, "Inventory jewelry and pack accessories", ChecklistCategory.JEWELRY, -2);
                add(template, "Save music backup on phone", ChecklistCategory.MUSIC_BACKUPS, -5);
                add(template, "Save a second music copy and cue notes", ChecklistCategory.MUSIC_BACKUPS, -2);
                add(template, "Prepare makeup and flowers", ChecklistCategory.MAKEUP, -3);
                add(template, "Pack alta, bindi, and touch-up kit", ChecklistCategory.MAKEUP, -1);
                add(template, "Inspect and pack chalanga", ChecklistCategory.CHALANGA, -1);
                add(template, "Arrange arrival and transport", ChecklistCategory.LOGISTICS, -2);
                add(template, "Pack chalanga and jewelry", ChecklistCategory.CHALANGA, -1);
                add(template, "Pack costume and touch-up kit", ChecklistCategory.COSTUME, 0);
                add(template, "Test music with sound system", ChecklistCategory.MUSIC_BACKUPS, 0);
                add(template, "Confirm sound check time and music controller", ChecklistCategory.MUSIC_BACKUPS, -1);
                add(template, "Bring water and extra clothes", ChecklistCategory.LOGISTICS, 0);
                add(template, "Confirm stage props and first aid", ChecklistCategory.LOGISTICS, 0);
            }
        }
        return template;
    }

    private static void add(ChecklistTemplate template, String title, ChecklistCategory category, int offset) {
        template.addItem(title, category, offset);
    }

    private static List<String> defaultJewelry() {
        return List.of("Choker necklace", "Long chain", "Netti chutti", "Jimikki earrings",
                "Odiyanam", "Bangles", "Nose ring", "Hair accessories");
    }
}
