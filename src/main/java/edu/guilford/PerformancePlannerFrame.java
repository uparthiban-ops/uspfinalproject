package edu.guilford;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.DefaultListSelectionModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.Timer;
import javax.swing.table.AbstractTableModel;
import javax.swing.JTable;

/** Main performance-planning UI for events, checklists, Day-of schedules, and post-show notes. */
public final class PerformancePlannerFrame extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final Color BURGUNDY = new Color(104, 18, 52);
    private static final Color DEEP_BURGUNDY = new Color(62, 10, 32);
    private static final Color GOLD = new Color(212, 175, 55);
    private static final Color CREAM = new Color(255, 248, 235);
    private static final Path DATA_FILE = Path.of("performance-planner-data.bin");
    private static final Path MUSIC_DIRECTORY = Path.of("performance-music");

    private final PracticePlannerFrame calendarWindow;
    private final PerformanceManager manager;
    private final DefaultListModel<PerformanceEvent> eventsModel = new DefaultListModel<>();
    private final JList<PerformanceEvent> eventsList = new JList<>(eventsModel);
    private final DefaultListModel<PerformanceEvent> reflectionsModel = new DefaultListModel<>();
    private final JList<PerformanceEvent> reflectionsList = new JList<>(reflectionsModel);
    private final JPanel savedReflectionDetails = new JPanel(new BorderLayout(8, 8));
    private final JPanel eventDetails = new JPanel(new BorderLayout(8, 8));
    private final JTabbedPane pages = new JTabbedPane();
    private final JComboBox<PerformanceEvent> dayOfEvent = new JComboBox<>();
    private final JPanel dayOfContent = new JPanel(new BorderLayout(8, 8));
    private final JPanel calendarContent = new JPanel(new BorderLayout(8, 8));
    private final JComboBox<PerformanceEventType> templateType = new JComboBox<>(PerformanceEventType.values());
    private final DefaultListModel<ChecklistTemplateItem> templateModel = new DefaultListModel<>();
    private final JList<ChecklistTemplateItem> templateList = new JList<>(templateModel);
    private final JLabel calendarMonthLabel = new JLabel("", JLabel.CENTER);
    private YearMonth calendarMonth = YearMonth.now();
    private String selectedEventId;
    private String selectedReflectionEventId;
    private int selectedEventTab;
    private boolean refreshingEventSelection;
    private boolean refreshingReflections;
    private final Timer countdownTimer;

    public PerformancePlannerFrame(PerformanceManager manager) {
        this(null, manager, null);
    }

    public PerformancePlannerFrame(PracticePlannerFrame calendarWindow, PerformanceManager manager) {
        this(calendarWindow, manager, null);
    }

    public PerformancePlannerFrame(PracticePlannerFrame calendarWindow, PerformanceManager manager,
                                   String initialEventId) {
        super("Performance Planner");
        this.calendarWindow = calendarWindow;
        this.manager = manager;
        this.selectedEventId = initialEventId;
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(480, 520));
        setSize(1100, 760);
        setLocationRelativeTo(null);
        JPanel window = new JPanel(new BorderLayout());
        JPanel navigation = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton back = button("Back to practice calendar", this::returnToCalendar);
        navigation.add(back);
        navigation.add(new JLabel("Performance planner · shared calendar"));
        window.add(navigation, BorderLayout.NORTH);
        window.add(pages, BorderLayout.CENTER);
        setContentPane(window);
        pages.addTab("Events", buildEventsPage());
        pages.addTab("Day-of", buildDayOfPage());
        pages.addTab("Calendar", buildCalendarPage());
        pages.addTab("Checklist templates", buildTemplatesPage());
        pages.addTab("Saved reflections", buildSavedReflectionsPage());
        eventsList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !refreshingEventSelection) {
                PerformanceEvent selected = eventsList.getSelectedValue();
                selectedEventId = selected == null ? null : selected.id();
                selectedEventTab = 0;
                renderEventDetails();
            }
        });
        reflectionsList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !refreshingReflections) {
                PerformanceEvent selected = reflectionsList.getSelectedValue();
                selectedReflectionEventId = selected == null ? null : selected.id();
                renderSavedReflection();
            }
        });
        templateType.addActionListener(event -> refreshTemplateItems());
        dayOfEvent.addActionListener(event -> renderDayOf());
        countdownTimer = new Timer(60_000, event -> renderEventDetails());
        countdownTimer.start();
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosed(java.awt.event.WindowEvent event) {
                countdownTimer.stop();
            }
        });
        refreshAll();
        applyTheme(window);
    }

    private void returnToCalendar() {
        dispose();
        if (calendarWindow != null) {
            calendarWindow.setVisible(true);
            calendarWindow.toFront();
            calendarWindow.requestFocus();
        }
    }

    private JPanel buildEventsPage() {
        JPanel page = new JPanel(new BorderLayout(8, 8));
        JPanel eventPane = new JPanel(new BorderLayout(4, 4));
        eventPane.setBorder(BorderFactory.createTitledBorder("Performance events"));
        eventsList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        eventsList.setCellRenderer((list, value, index, selected, focused) -> {
            String eventText = "<b>" + escape(value.title()) + "</b><br>"
                    + value.eventType() + " · " + value.date() + " · " + value.status();
            if (value.status() == PerformanceStatus.COMPLETED) {
                eventText = "<strike>" + eventText + "</strike>";
            }
            JLabel label = new JLabel("<html>" + eventText + "</html>");
            label.setOpaque(true);
            label.setBackground(selected ? GOLD : BURGUNDY);
            label.setForeground(selected ? DEEP_BURGUNDY : CREAM);
            label.setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8));
            return label;
        });
        eventPane.add(new JScrollPane(eventsList), BorderLayout.CENTER);
        JPanel actions = new JPanel(new GridLayout(0, 1, 4, 4));
        actions.add(button("New event", this::createEvent));
        actions.add(button("Edit event", () -> editEvent(selectedEvent())));
        actions.add(button("Mark completed / upcoming", this::toggleCompleted));
        actions.add(button("Delete event", this::deleteEvent));
        eventPane.add(actions, BorderLayout.SOUTH);
        eventPane.setPreferredSize(new Dimension(250, 500));
        page.add(eventPane, BorderLayout.WEST);
        page.add(eventDetails, BorderLayout.CENTER);
        return page;
    }

    private JPanel buildDayOfPage() {
        JPanel page = new JPanel(new BorderLayout(8, 8));
        JPanel selector = new JPanel(new FlowLayout(FlowLayout.LEFT));
        selector.add(new JLabel("Event:"));
        dayOfEvent.setRenderer((list, value, index, selected, focused) -> {
            JLabel label = new JLabel(value == null ? "No upcoming events" : value.title() + " · " + value.date());
            label.setOpaque(true);
            label.setBackground(selected ? GOLD : CREAM);
            label.setForeground(DEEP_BURGUNDY);
            return label;
        });
        selector.add(dayOfEvent);
        page.add(selector, BorderLayout.NORTH);
        page.add(new JScrollPane(dayOfContent), BorderLayout.CENTER);
        return page;
    }

    private JPanel buildCalendarPage() {
        JPanel page = new JPanel(new BorderLayout(8, 8));
        JPanel heading = new JPanel(new FlowLayout(FlowLayout.CENTER));
        heading.add(button("Previous month", () -> { calendarMonth = calendarMonth.minusMonths(1); renderCalendar(); }));
        heading.add(calendarMonthLabel);
        heading.add(button("Next month", () -> { calendarMonth = calendarMonth.plusMonths(1); renderCalendar(); }));
        page.add(heading, BorderLayout.NORTH);
        page.add(calendarContent, BorderLayout.CENTER);
        return page;
    }

    private JPanel buildTemplatesPage() {
        JPanel page = new JPanel(new BorderLayout(8, 8));
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT));
        header.add(new JLabel("Event type:"));
        header.add(templateType);
        page.add(header, BorderLayout.NORTH);
        enableClickToToggleSelection(templateList);
        templateList.setToolTipText("Click items to select multiple; click a selected item again to deselect it.");
        templateList.setCellRenderer((list, value, index, selected, focused) -> {
            JLabel label = new JLabel(value.dueOffsetDays() + " days · " + value.category()
                    + " · " + value.title());
            label.setOpaque(true);
            boolean highlighted = RecentEditHighlights.isHighlighted(value);
            label.setBackground(selected ? GOLD : highlighted
                    ? RecentEditHighlights.HIGHLIGHT_COLOR : BURGUNDY);
            label.setForeground(selected || highlighted ? DEEP_BURGUNDY : CREAM);
            label.setBorder(BorderFactory.createEmptyBorder(5, 7, 5, 7));
            return label;
        });
        page.add(new JScrollPane(templateList), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(button("Add item", this::addTemplateItem));
        actions.add(button("Edit selected item", this::editTemplateItem));
        actions.add(button("Remove selected", this::removeTemplateItem));
        actions.add(button("Move up", () -> moveTemplateItem(-1)));
        actions.add(button("Move down", () -> moveTemplateItem(1)));
        page.add(actions, BorderLayout.SOUTH);
        return page;
    }

    private JPanel buildSavedReflectionsPage() {
        JPanel page = new JPanel(new BorderLayout(8, 8));
        JPanel pastEvents = new JPanel(new BorderLayout(4, 4));
        pastEvents.setBorder(BorderFactory.createTitledBorder("Completed performances"));
        reflectionsList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        reflectionsList.setCellRenderer((list, value, index, selected, focused) -> {
            JLabel label = new JLabel("<html><b>" + escape(value.title()) + "</b><br>"
                    + value.date() + " · " + value.eventType() + "</html>");
            label.setOpaque(true);
            label.setBackground(selected ? GOLD : BURGUNDY);
            label.setForeground(selected ? DEEP_BURGUNDY : CREAM);
            label.setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8));
            return label;
        });
        pastEvents.add(new JScrollPane(reflectionsList), BorderLayout.CENTER);
        pastEvents.setPreferredSize(new Dimension(260, 500));
        page.add(pastEvents, BorderLayout.WEST);
        page.add(savedReflectionDetails, BorderLayout.CENTER);
        return page;
    }

    // Refresh all panels from the manager while preserving the selected event where possible.
    private void refreshAll() {
        refreshingEventSelection = true;
        try {
            eventsModel.clear();
            manager.events().stream().sorted(java.util.Comparator
                    .comparingInt((PerformanceEvent event) ->
                            event.status() == PerformanceStatus.UPCOMING ? 0 : 1)
                    .thenComparing(PerformanceEvent::date)
                    .thenComparing(PerformanceEvent::title)).forEach(eventsModel::addElement);
            int selectedIndex = -1;
            if (selectedEventId != null) {
                for (int i = 0; i < eventsModel.size(); i++) {
                    if (eventsModel.get(i).id().equals(selectedEventId)) {
                        selectedIndex = i;
                        break;
                    }
                }
            }
            if (selectedIndex < 0 && !eventsModel.isEmpty()) selectedIndex = 0;
            if (selectedIndex >= 0) eventsList.setSelectedIndex(selectedIndex);
            selectedEventId = eventsList.getSelectedValue() == null
                    ? null : eventsList.getSelectedValue().id();
        } finally {
            refreshingEventSelection = false;
        }
        refreshDayOfEvents();
        refreshTemplateItems();
        renderEventDetails();
        refreshSavedReflections();
        renderCalendar();
        applyTheme(pages);
    }

    // Build the selected event's tabs from its saved details and child records.
    private void renderEventDetails() {
        eventDetails.removeAll();
        PerformanceEvent event = selectedEvent();
        if (event == null) {
            JLabel empty = new JLabel("Create a performance event to begin planning.", JLabel.CENTER);
            eventDetails.add(empty, BorderLayout.CENTER);
            eventDetails.revalidate();
            eventDetails.repaint();
            return;
        }
        JPanel summary = new JPanel(new GridLayout(0, 1, 3, 3));
        PerformanceCountdown countdown = manager.countdown(event, java.time.LocalDateTime.now());
        summary.add(new JLabel(event.title() + " · " + event.eventType() + " · " + event.date()
                + (event.showTime() == null ? "" : " at " + event.showTime())));
        summary.add(new JLabel(countdown.label() + "    ·    "
                + manager.itemsDueThisWeek(event, LocalDate.now()) + " items due this week"));
        long done = event.checklist().stream().filter(ChecklistItem::isDone).count();
        JProgressBar progress = new JProgressBar(0, 100);
        progress.setValue(manager.checklistProgress(event));
        progress.setStringPainted(true);
        progress.setString("Checklist progress: " + done + "/" + event.checklist().size());
        progress.getAccessibleContext().setAccessibleName("Checklist progress");
        summary.add(progress);
        eventDetails.add(summary, BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Event details", buildEventInfoPanel(event));
        tabs.addTab("Checklist", buildChecklistPanel(event));
        tabs.addTab("Costumes & jewelry", buildCostumesJewelryPanel(event));
        tabs.addTab("Margam / running order", buildMargamPanel(event));
        tabs.addTab("Logistics", buildLogisticsPanel(event));
        tabs.addTab("Reflection", buildReflectionPanel(event));
        tabs.addChangeListener(change -> {
            if (tabs.getSelectedIndex() >= 0) selectedEventTab = tabs.getSelectedIndex();
        });
        tabs.setSelectedIndex(Math.min(selectedEventTab, tabs.getTabCount() - 1));
        eventDetails.add(tabs, BorderLayout.CENTER);
        eventDetails.revalidate();
        eventDetails.repaint();
        applyTheme(eventDetails);
    }

    private void refreshSavedReflections() {
        refreshingReflections = true;
        try {
            reflectionsModel.clear();
            manager.events().stream()
                    .filter(event -> event.status() == PerformanceStatus.COMPLETED)
                    .sorted(java.util.Comparator.comparing(PerformanceEvent::date).reversed()
                            .thenComparing(PerformanceEvent::title))
                    .forEach(reflectionsModel::addElement);
            int selectedIndex = -1;
            if (selectedReflectionEventId != null) {
                for (int i = 0; i < reflectionsModel.size(); i++) {
                    if (reflectionsModel.get(i).id().equals(selectedReflectionEventId)) {
                        selectedIndex = i;
                        break;
                    }
                }
            }
            if (selectedIndex < 0 && !reflectionsModel.isEmpty()) selectedIndex = 0;
            if (selectedIndex >= 0) reflectionsList.setSelectedIndex(selectedIndex);
            PerformanceEvent selected = reflectionsList.getSelectedValue();
            selectedReflectionEventId = selected == null ? null : selected.id();
        } finally {
            refreshingReflections = false;
        }
        renderSavedReflection();
    }

    private void renderSavedReflection() {
        savedReflectionDetails.removeAll();
        PerformanceEvent event = manager.events().stream()
                .filter(candidate -> candidate.id().equals(selectedReflectionEventId)
                        && candidate.status() == PerformanceStatus.COMPLETED)
                .findFirst().orElse(null);
        if (event == null) {
            savedReflectionDetails.add(new JLabel("Completed performances with saved reflections will appear here.",
                    JLabel.CENTER), BorderLayout.CENTER);
        } else {
            savedReflectionDetails.add(buildReflectionPanel(event), BorderLayout.CENTER);
        }
        savedReflectionDetails.revalidate();
        savedReflectionDetails.repaint();
        applyTheme(savedReflectionDetails);
    }

    private JPanel buildEventInfoPanel(PerformanceEvent event) {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel fields = new JPanel(new GridLayout(0, 2, 6, 6));
        JTextField title = new JTextField(event.title());
        JTextField date = new JTextField(event.date().toString());
        JTextField call = new JTextField(event.callTime() == null ? "" : event.callTime().toString());
        JTextField show = new JTextField(event.showTime() == null ? "" : event.showTime().toString());
        JTextField venue = new JTextField(event.venue());
        JTextArea notes = new JTextArea(event.notes(), 4, 24);
        fields.add(new JLabel("Title")); fields.add(title);
        fields.add(new JLabel("Show date (YYYY-MM-DD)")); fields.add(date);
        fields.add(new JLabel("Call time (HH:MM, optional)")); fields.add(call);
        fields.add(new JLabel("Show time (HH:MM, optional)")); fields.add(show);
        fields.add(new JLabel("Venue")); fields.add(venue);
        fields.add(new JLabel("Notes")); fields.add(new JScrollPane(notes));
        panel.add(fields, BorderLayout.NORTH);
        panel.add(button("Save event details", () -> {
            try {
                event.setTitle(title.getText());
                event.setDate(LocalDate.parse(date.getText().trim()));
                event.setCallTime(parseOptionalTime(call.getText()));
                event.setShowTime(parseOptionalTime(show.getText()));
                event.setVenue(venue.getText());
                event.setNotes(notes.getText());
                persistAndRefresh();
            } catch (IllegalArgumentException | DateTimeParseException ex) {
                error("Check the event title, date, and optional times (HH:MM). " + ex.getMessage());
            }
        }), BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildChecklistPanel(PerformanceEvent event) {
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        DefaultListModel<ChecklistItem> model = new DefaultListModel<>();
        event.checklist().forEach(model::addElement);
        JList<ChecklistItem> list = new JList<>(model);
        enableClickToToggleSelection(list);
        list.setToolTipText("Click items to select multiple; click a selected item again to deselect it.");
        list.setCellRenderer((items, item, index, selected, focused) -> {
            String check = item.isDone() ? "✓" : "○";
            String assignee = item.assigneeName().isBlank() ? "" : " · Assigned: " + item.assigneeName();
            String responsiblePerson = item.responsiblePerson().isBlank() ? ""
                    : " · Person: " + item.responsiblePerson();
            boolean highlighted = RecentEditHighlights.isHighlighted(item);
            JLabel label = new JLabel(check + "  " + item.dueDate(event.date()) + " · "
                    + item.category() + " · " + item.title() + assignee + responsiblePerson);
            label.setOpaque(true);
            label.setBackground(selected ? GOLD : highlighted
                    ? RecentEditHighlights.HIGHLIGHT_COLOR : BURGUNDY);
            label.setForeground(selected || highlighted ? DEEP_BURGUNDY
                    : item.isDone() ? Color.LIGHT_GRAY : CREAM);
            label.setBorder(BorderFactory.createEmptyBorder(5, 7, 5, 7));
            return label;
        });
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(button("Add", () -> { editChecklistItem(event, null); }));
        actions.add(button("Mark selected done", () ->
                setSelectedChecklistDone(list.getSelectedValuesList(), true)));
        actions.add(button("Mark selected not done", () ->
                setSelectedChecklistDone(list.getSelectedValuesList(), false)));
        actions.add(button("Edit first selected", () -> editChecklistItem(event, list.getSelectedValue())));
        actions.add(button("Draft email", () -> draftTaskEmails(event, list.getSelectedValuesList())));
        actions.add(button("Remove selected", () -> {
            List<ChecklistItem> selected = list.getSelectedValuesList();
            if (!selected.isEmpty()) {
                selected.forEach(item -> event.removeChecklistItem(item.id()));
                persistAndRefresh();
            }
        }));
        panel.add(actions, BorderLayout.SOUTH);
        list.getInputMap().put(javax.swing.KeyStroke.getKeyStroke("SPACE"), "toggle");
        list.getActionMap().put("toggle", new javax.swing.AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent action) {
                List<ChecklistItem> selected = list.getSelectedValuesList();
                if (!selected.isEmpty()) {
                    selected.forEach(item -> item.setDone(!item.isDone()));
                    persistAndRefresh();
                }
            }
        });
        return panel;
    }

    private void setSelectedChecklistDone(List<ChecklistItem> selected, boolean done) {
        if (selected.isEmpty()) return;
        selected.forEach(item -> item.setDone(done));
        persistAndRefresh();
    }

    // Validate assignments, group selected tasks by recipient, and open email drafts on request.
    private void draftTaskEmails(PerformanceEvent event, List<ChecklistItem> selected) {
        if (selected.isEmpty()) {
            error("Select at least one checklist task to draft an email.");
            return;
        }
        List<String> unassigned = selected.stream().filter(item -> item.assigneeEmail().isBlank())
                .map(ChecklistItem::title).toList();
        if (!unassigned.isEmpty()) {
            error("Assign a name and email address to each selected task first:\n"
                    + String.join("\n", unassigned));
            return;
        }
        Map<String, List<ChecklistItem>> tasksByEmail = new LinkedHashMap<>();
        for (ChecklistItem item : selected) {
            tasksByEmail.computeIfAbsent(item.assigneeEmail().toLowerCase(Locale.ROOT),
                    ignored -> new ArrayList<>()).add(item);
        }
        String confirmation = "Open " + tasksByEmail.size() + " email draft"
                + (tasksByEmail.size() == 1 ? "" : "s") + " in your mail app?";
        if (JOptionPane.showConfirmDialog(this, confirmation, "Draft task emails",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.MAIL)) {
            error("This computer has no supported default mail app. Set up a mail app and try again.");
            return;
        }
        for (List<ChecklistItem> tasks : tasksByEmail.values()) {
            ChecklistItem first = tasks.get(0);
            StringBuilder body = new StringBuilder("Hello ")
                    .append(first.assigneeName().isBlank() ? "there" : first.assigneeName())
                    .append(",\r\n\r\nYou have been assigned these tasks for ")
                    .append(event.title()).append(" (").append(event.eventType()).append(").\r\n")
                    .append("Performance date: ").append(event.date()).append("\r\n");
            if (!event.venue().isBlank()) body.append("Venue: ").append(event.venue()).append("\r\n");
            body.append("\r\n");
            for (ChecklistItem item : tasks) {
                body.append("- ").append(item.title()).append(" — due ")
                        .append(item.dueDate(event.date()));
                if (item.dueTime() != null) body.append(" at ").append(item.dueTime());
                body.append("\r\n");
                if (!item.notes().isBlank()) body.append("  Notes: ").append(item.notes()).append("\r\n");
            }
            body.append("\r\nPlease let me know if you have any questions.\r\n");
            String subject = "Performance tasks: " + event.title();
            String mailto = "mailto:" + first.assigneeEmail().replace("%", "%25") + "?subject="
                    + encodeMailValue(subject) + "&body=" + encodeMailValue(body.toString());
            try {
                Desktop.getDesktop().mail(URI.create(mailto));
            } catch (IOException | IllegalArgumentException | UnsupportedOperationException
                     | SecurityException ex) {
                error("Could not open the email draft for " + first.assigneeEmail() + ": " + ex.getMessage());
                return;
            }
        }
    }

    private String encodeMailValue(String value) {
        return URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20");
    }

    // Reuse this editor for normal checklist tasks and the Day-of checklist.
    private void editChecklistItem(PerformanceEvent event, ChecklistItem existing) {
        JTextField title = new JTextField(existing == null ? "" : existing.title());
        JComboBox<ChecklistCategory> category = new JComboBox<>(ChecklistCategory.values());
        if (existing != null) category.setSelectedItem(existing.category());
        JTextField dueDate = new JTextField(existing == null ? event.date().toString()
                : existing.dueDate(event.date()).toString());
        JTextField time = new JTextField(existing == null || existing.dueTime() == null
                ? "" : existing.dueTime().toString());
        JTextField assigneeName = new JTextField(existing == null ? "" : existing.assigneeName());
        JTextField assigneeEmail = new JTextField(existing == null ? "" : existing.assigneeEmail());
        JTextField responsiblePerson = new JTextField(
                existing == null ? "" : existing.responsiblePerson());
        JTextArea notes = new JTextArea(existing == null ? "" : existing.notes(), 3, 22);
        JPanel fields = form(new String[]{"Title", "Category", "Due date (YYYY-MM-DD)",
                "Due time (optional)", "Assignee name", "Assignee email",
                "Person responsible (optional)", "Notes"},
                title, category, dueDate, time, assigneeName, assigneeEmail,
                responsiblePerson, new JScrollPane(notes));
        if (JOptionPane.showConfirmDialog(this, fields, existing == null ? "Add checklist item" : "Edit checklist item",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            if (existing == null) {
                ChecklistItem item = new ChecklistItem(title.getText(), (ChecklistCategory) category.getSelectedItem(),
                        0, event.checklist().size());
                item.setDueDate(event.date(), LocalDate.parse(dueDate.getText().trim()));
                item.setDueTime(parseOptionalTime(time.getText()));
                item.setAssignee(assigneeName.getText(), assigneeEmail.getText());
                item.setResponsiblePerson(responsiblePerson.getText());
                item.setNotes(notes.getText());
                event.addChecklistItem(item);
            } else {
                existing.setTitle(title.getText());
                existing.setCategory((ChecklistCategory) category.getSelectedItem());
                existing.setDueDate(event.date(), LocalDate.parse(dueDate.getText().trim()));
                existing.setDueTime(parseOptionalTime(time.getText()));
                existing.setAssignee(assigneeName.getText(), assigneeEmail.getText());
                existing.setResponsiblePerson(responsiblePerson.getText());
                existing.setNotes(notes.getText());
            }
            if (persistAndRefresh() && existing != null) {
                highlightChecklistItem(existing);
            }
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            error("Enter a title, valid due date/time, and both assignee name and email (or leave both blank). "
                    + ex.getMessage());
        }
    }

    private JPanel buildCostumesJewelryPanel(PerformanceEvent event) {
        JPanel panel = new JPanel(new GridLayout(1, 2, 8, 8));
        DefaultListModel<PerformanceCostume> costumes = new DefaultListModel<>();
        event.costumes().forEach(costumes::addElement);
        JList<PerformanceCostume> costumeList = new JList<>(costumes);
        enableClickToToggleSelection(costumeList);
        costumeList.setToolTipText("Click items to select multiple; click a selected item again to deselect it.");
        costumeList.setCellRenderer((list, costume, index, selected, focused) -> {
            JLabel label = new JLabel(costume.name() + " · " + costume.pieces().size() + " pieces · "
                    + costume.pieces().stream().filter(PerformanceCostume.CostumePiece::isPacked).count() + " packed");
            label.setOpaque(true); label.setBackground(selected ? GOLD : BURGUNDY);
            label.setForeground(selected ? DEEP_BURGUNDY : CREAM); label.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
            return label;
        });
        JPanel costumePanel = titled("Costumes (" + event.costumes().size() + ") · "
                + event.totalCostumePieces() + " pieces · " + event.packedCostumePieces()
                + "/" + event.totalCostumePieces() + " packed");
        costumePanel.add(new JScrollPane(costumeList), BorderLayout.CENTER);
        JPanel costumeActions = new JPanel(new GridLayout(0, 2, 4, 4));
        costumeActions.add(button("Add", () -> addCostume(event)));
        costumeActions.add(button("Edit pieces / worn pieces", () -> editCostume(event, costumeList.getSelectedValue())));
        costumeActions.add(button("Remove selected", () -> {
            List<PerformanceCostume> selected = costumeList.getSelectedValuesList();
            if (!selected.isEmpty()) {
                selected.forEach(costume -> event.removeCostume(costume.id()));
                persistAndRefresh();
            }
        }));
        costumePanel.add(costumeActions, BorderLayout.SOUTH);

        DefaultListModel<JewelryItem> jewelryModel = new DefaultListModel<>();
        event.jewelry().forEach(jewelryModel::addElement);
        JList<JewelryItem> jewelryList = new JList<>(jewelryModel);
        enableClickToToggleSelection(jewelryList);
        jewelryList.setToolTipText("Click items to select multiple; click a selected item again to deselect it.");
        jewelryList.setCellRenderer((list, item, index, selected, focused) -> {
            JLabel label = new JLabel((item.isPacked() ? "✓ " : "○ ") + item.name() + " ×" + item.quantity()
                    + (item.notes().isBlank() ? "" : " · " + item.notes()));
            label.setOpaque(true); label.setBackground(selected ? GOLD : BURGUNDY);
            label.setForeground(selected ? DEEP_BURGUNDY : CREAM); label.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
            return label;
        });
        JPanel jewelryPanel = titled("Jewelry");
        jewelryPanel.add(new JScrollPane(jewelryList), BorderLayout.CENTER);
        JPanel jewelryActions = new JPanel(new GridLayout(0, 2, 4, 4));
        jewelryActions.add(button("Add", () -> editJewelry(event, null)));
        jewelryActions.add(button("Edit / packed", () -> editJewelry(event, jewelryList.getSelectedValue())));
        jewelryActions.add(button("Mark packed", () -> setJewelryPacked(jewelryList.getSelectedValuesList(), true)));
        jewelryActions.add(button("Mark unpacked", () -> setJewelryPacked(jewelryList.getSelectedValuesList(), false)));
        jewelryActions.add(button("Remove selected", () -> {
            List<JewelryItem> selected = jewelryList.getSelectedValuesList();
            if (!selected.isEmpty()) {
                selected.forEach(item -> event.removeJewelry(item.id()));
                persistAndRefresh();
            }
        }));
        jewelryPanel.add(jewelryActions, BorderLayout.SOUTH);
        panel.add(costumePanel);
        panel.add(jewelryPanel);
        return panel;
    }

    private void setJewelryPacked(List<JewelryItem> selected, boolean packed) {
        if (selected.isEmpty()) return;
        selected.forEach(item -> item.setPacked(packed));
        persistAndRefresh();
    }

    private void addCostume(PerformanceEvent event) {
        String name = JOptionPane.showInputDialog(this, "Costume name / label:", "Add costume",
                JOptionPane.PLAIN_MESSAGE);
        if (name == null) return;
        try { event.addCostume(name); persistAndRefresh(); }
        catch (IllegalArgumentException ex) { error(ex.getMessage()); }
    }

    private void editCostume(PerformanceEvent event, PerformanceCostume costume) {
        if (costume == null) return;
        JTextField name = new JTextField(costume.name());
        CostumeTableModel tableModel = new CostumeTableModel(costume.pieces());
        JTable table = new JTable(tableModel);
        table.setFillsViewportHeight(true);
        table.setSelectionModel(new ClickToggleSelectionModel());
        DefaultListModel<MargamPiece> margamModel = new DefaultListModel<>();
        event.margamOrder().forEach(margamModel::addElement);
        JList<MargamPiece> margamList = new JList<>(margamModel);
        enableClickToToggleSelection(margamList);
        margamList.setCellRenderer((list, piece, index, selected, focused) -> {
            JLabel label = new JLabel(piece.name());
            label.setOpaque(true); label.setBackground(selected ? GOLD : BURGUNDY);
            label.setForeground(selected ? DEEP_BURGUNDY : CREAM);
            return label;
        });
        margamList.setSelectedValue(null, false);
        for (int i = 0; i < margamModel.size(); i++) {
            if (costume.margamItemIds().contains(margamModel.get(i).id())) margamList.addSelectionInterval(i, i);
        }
        JPanel content = new JPanel(new BorderLayout(6, 6));
        content.add(form(new String[]{"Costume name"}, name), BorderLayout.NORTH);
        JPanel piecePanel = new JPanel(new BorderLayout());
        piecePanel.setBorder(BorderFactory.createTitledBorder("Pieces · edit names and packed status"));
        piecePanel.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel pieceActions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        pieceActions.add(button("Add piece", () -> tableModel.addPiece()));
        pieceActions.add(button("Remove selected pieces", () -> tableModel.removePieces(table.getSelectedRows())));
        piecePanel.add(pieceActions, BorderLayout.SOUTH);
        JPanel wornPanel = new JPanel(new BorderLayout());
        wornPanel.setBorder(BorderFactory.createTitledBorder("Worn for margam items"));
        wornPanel.add(new JScrollPane(margamList), BorderLayout.CENTER);
        JPanel split = new JPanel(new GridLayout(1, 2, 8, 8));
        split.add(piecePanel); split.add(wornPanel);
        content.add(split, BorderLayout.CENTER);
        content.setPreferredSize(new Dimension(650, 400));
        if (JOptionPane.showConfirmDialog(this, content, "Edit costume",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
            costume.setName(name.getText());
            tableModel.applyTo(costume);
            costume.setWornFor(margamList.getSelectedValuesList().stream().map(MargamPiece::id).toList());
            persistAndRefresh();
        } catch (IllegalArgumentException ex) { error(ex.getMessage()); }
    }

    private void editJewelry(PerformanceEvent event, JewelryItem item) {
        JTextField name = new JTextField(item == null ? "" : item.name());
        JSpinner quantity = new JSpinner(new SpinnerNumberModel(item == null ? 1 : item.quantity(), 1, 99, 1));
        JCheckBox packed = new JCheckBox("Packed", item != null && item.isPacked());
        JTextArea notes = new JTextArea(item == null ? "" : item.notes(), 3, 20);
        JPanel fields = form(new String[]{"Name", "Quantity", "Packed", "Notes"},
                name, quantity, packed, new JScrollPane(notes));
        if (JOptionPane.showConfirmDialog(this, fields, item == null ? "Add jewelry" : "Edit jewelry",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            if (item == null) item = event.addJewelry(name.getText(), (Integer) quantity.getValue(), notes.getText());
            else { item.setName(name.getText()); item.setQuantity((Integer) quantity.getValue()); item.setNotes(notes.getText()); }
            item.setPacked(packed.isSelected());
            persistAndRefresh();
        } catch (IllegalArgumentException ex) { error(ex.getMessage()); }
    }

    private JPanel buildMargamPanel(PerformanceEvent event) {
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        JPanel runningOrderPanel = new JPanel(new BorderLayout(6, 6));
        DefaultListModel<MargamPiece> model = new DefaultListModel<>();
        event.margamOrder().forEach(model::addElement);
        JList<MargamPiece> list = new JList<>(model);
        enableClickToToggleSelection(list);
        list.setToolTipText("Click items to select multiple; click a selected item again to deselect it.");
        list.setCellRenderer((values, piece, index, selected, focused) -> {
            String costume = event.costumes().stream().filter(value -> value.id().equals(piece.costumeId()))
                    .map(PerformanceCostume::name).findFirst().orElse("No costume");
            JLabel label = new JLabel((index + 1) + ". " + piece.name() + " · " + piece.duration()
                    .toMinutes() + " min · " + (piece.raga().isBlank() ? "raga —" : piece.raga())
                    + " · " + (piece.tala().isBlank() ? "tala —" : piece.tala()) + " · " + costume);
            label.setOpaque(true); label.setBackground(selected ? GOLD : BURGUNDY);
            label.setForeground(selected ? DEEP_BURGUNDY : CREAM); label.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
            return label;
        });
        runningOrderPanel.add(new JScrollPane(list), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(button("Add piece", () -> editMargamPiece(event, null)));
        actions.add(button("Edit selected", () -> editMargamPiece(event, list.getSelectedValue())));
        actions.add(button("Remove selected", () -> {
            List<MargamPiece> selected = list.getSelectedValuesList();
            if (!selected.isEmpty()) {
                selected.forEach(piece -> event.removeMargamPiece(piece.id()));
                persistAndRefresh();
            }
        }));
        actions.add(button("Move up", () -> moveMargam(event, list.getSelectedValuesList(), -1)));
        actions.add(button("Move down", () -> moveMargam(event, list.getSelectedValuesList(), 1)));
        actions.add(new JLabel("Estimated runtime: " + event.estimatedRuntime()));
        runningOrderPanel.add(actions, BorderLayout.SOUTH);
        panel.add(runningOrderPanel, BorderLayout.CENTER);
        JPanel musicPanel = buildMusicBackupPanel(event);
        musicPanel.setPreferredSize(new Dimension(500, 190));
        panel.add(musicPanel, BorderLayout.SOUTH);
        return panel;
    }

    private void editMargamPiece(PerformanceEvent event, MargamPiece existing) {
        JTextField name = new JTextField(existing == null ? "" : existing.name());
        JTextField raga = new JTextField(existing == null ? "" : existing.raga());
        JTextField tala = new JTextField(existing == null ? "" : existing.tala());
        JSpinner minutes = new JSpinner(new SpinnerNumberModel(existing == null ? 0
                : (int) existing.duration().toMinutes(), 0, 600, 1));
        JComboBox<CostumeOption> costume = new JComboBox<>();
        costume.addItem(new CostumeOption("", "No costume"));
        for (PerformanceCostume value : event.costumes()) costume.addItem(new CostumeOption(value.id(), value.name()));
        if (existing != null) {
            for (int i = 0; i < costume.getItemCount(); i++)
                if (costume.getItemAt(i).id().equals(existing.costumeId())) costume.setSelectedIndex(i);
        }
        JPanel fields = form(new String[]{"Piece name", "Raga (optional)", "Tala (optional)",
                "Duration in minutes", "Costume worn"}, name, raga, tala, minutes, costume);
        if (JOptionPane.showConfirmDialog(this, fields, existing == null ? "Add margam item" : "Edit margam item",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            CostumeOption selected = (CostumeOption) costume.getSelectedItem();
            if (existing == null) event.addMargamPiece(name.getText(), raga.getText(), tala.getText(),
                    Duration.ofMinutes((Integer) minutes.getValue()), selected == null ? "" : selected.id());
            else {
                existing.setName(name.getText()); existing.setRaga(raga.getText()); existing.setTala(tala.getText());
                existing.setDuration(Duration.ofMinutes((Integer) minutes.getValue()));
                existing.setCostumeId(selected == null ? "" : selected.id());
            }
            persistAndRefresh();
        } catch (IllegalArgumentException ex) { error(ex.getMessage()); }
    }

    private void moveMargam(PerformanceEvent event, List<MargamPiece> selected, int offset) {
        if (selected.isEmpty()) return;
        List<MargamPiece> orderedSelection = new ArrayList<>(selected);
        orderedSelection.sort(java.util.Comparator.comparingInt(event.margamOrder()::indexOf));
        if (offset > 0) java.util.Collections.reverse(orderedSelection);
        for (MargamPiece piece : orderedSelection) {
            int index = event.margamOrder().indexOf(piece);
            int target = index + offset;
            if (target >= 0 && target < event.margamOrder().size())
                event.moveMargamPiece(piece.id(), target);
        }
        persistAndRefresh();
    }

    private JPanel buildLogisticsPanel(PerformanceEvent event) {
        DefaultListModel<ChecklistItem> logisticsModel = new DefaultListModel<>();
        event.logisticsChecklist().forEach(logisticsModel::addElement);
        JList<ChecklistItem> logisticsList = new JList<>(logisticsModel);
        enableClickToToggleSelection(logisticsList);
        logisticsList.setToolTipText("Click a checkbox to complete an item; select its text to edit or remove it.");
        logisticsList.setCellRenderer((list, item, index, selected, focused) -> {
            boolean highlighted = RecentEditHighlights.isHighlighted(item);
            Color background = selected ? GOLD : highlighted
                    ? RecentEditHighlights.HIGHLIGHT_COLOR : BURGUNDY;
            Color foreground = selected || highlighted ? DEEP_BURGUNDY : CREAM;
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(true);
            row.setBackground(background);
            row.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
            JCheckBox done = new JCheckBox(item.title(), item.isDone());
            done.setOpaque(false);
            done.setForeground(foreground);
            row.add(done, BorderLayout.CENTER);
            JLabel person = new JLabel("Person: "
                    + (item.responsiblePerson().isBlank() ? "Unassigned" : item.responsiblePerson()));
            person.setForeground(foreground);
            row.add(person, BorderLayout.EAST);
            return row;
        });
        logisticsList.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent click) {
                if (click.getClickCount() != 1) return;
                int index = logisticsList.locationToIndex(click.getPoint());
                java.awt.Rectangle bounds = logisticsList.getCellBounds(index, index);
                if (index >= 0 && bounds != null && bounds.contains(click.getPoint())
                        && click.getX() - bounds.x <= 24) {
                    ChecklistItem item = logisticsModel.get(index);
                    item.setDone(!item.isDone());
                    persistAndRefresh();
                }
            }
        });
        JPanel logisticsPanel = titled("Logistics");
        logisticsPanel.add(new JScrollPane(logisticsList), BorderLayout.CENTER);
        JPanel logisticsActions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        logisticsActions.add(button("Add item", () -> editLogisticsItem(event, null)));
        logisticsActions.add(button("Edit selected", () ->
                editLogisticsItem(event, logisticsList.getSelectedValue())));
        logisticsActions.add(button("Remove selected", () -> {
            List<ChecklistItem> selected = logisticsList.getSelectedValuesList();
            if (!selected.isEmpty()) {
                selected.forEach(item -> event.removeChecklistItem(item.id()));
                persistAndRefresh();
            }
        }));
        logisticsPanel.add(logisticsActions, BorderLayout.SOUTH);
        return logisticsPanel;
    }

    private void editLogisticsItem(PerformanceEvent event, ChecklistItem existing) {
        JTextField item = new JTextField(existing == null ? "" : existing.title());
        JTextField person = new JTextField(existing == null ? "" : existing.responsiblePerson());
        JPanel fields = form(new String[]{"Item", "Person responsible (optional)"}, item, person);
        applyTheme(fields);
        if (JOptionPane.showConfirmDialog(this, fields,
                existing == null ? "Add logistics item" : "Edit logistics item",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            if (existing == null) {
                event.addLogistics(item.getText(), person.getText());
            } else {
                existing.setTitle(item.getText());
                existing.setResponsiblePerson(person.getText());
            }
            if (persistAndRefresh() && existing != null) {
                highlightChecklistItem(existing);
            }
        } catch (IllegalArgumentException ex) {
            error(ex.getMessage());
        }
    }

    private JPanel buildMusicBackupPanel(PerformanceEvent event) {
        DefaultListModel<String> musicModel = new DefaultListModel<>();
        event.musicBackups().forEach(musicModel::addElement);
        JList<String> musicList = new JList<>(musicModel);
        enableClickToToggleSelection(musicList);
        musicList.setToolTipText("Click items to select multiple; click a selected item again to deselect it.");
        JPanel musicPanel = titled("MP3 music backups");
        musicPanel.add(new JScrollPane(musicList), BorderLayout.CENTER);
        JPanel musicActions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        musicActions.add(button("Import MP3", () -> importMp3(event)));
        musicActions.add(button("Remove selected music", () -> {
            List<String> selected = musicList.getSelectedValuesList();
            if (!selected.isEmpty()) {
                selected.forEach(event::removeMusicBackup);
                persistAndRefresh();
            }
        }));
        musicPanel.add(musicActions, BorderLayout.SOUTH);
        return musicPanel;
    }

    private void importMp3(PerformanceEvent event) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose an MP3 file to store with this event");
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("MP3 audio", "mp3"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path source = chooser.getSelectedFile().toPath();
        if (!source.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp3")) {
            error("Choose a file with the .mp3 extension.");
            return;
        }
        try {
            Files.createDirectories(MUSIC_DIRECTORY);
            String safeName = source.getFileName().toString().replaceAll("[^A-Za-z0-9._-]", "_");
            Path stored = MUSIC_DIRECTORY.resolve(event.id() + "-" + java.util.UUID.randomUUID()
                    + "-" + safeName);
            Files.copy(source, stored, StandardCopyOption.REPLACE_EXISTING);
            event.addMusicBackup(stored.toAbsolutePath().toString());
            persistAndRefresh();
        } catch (IOException | IllegalArgumentException ex) {
            error("Could not import MP3: " + ex.getMessage());
        }
    }

    private JPanel buildReflectionPanel(PerformanceEvent event) {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        if (event.status() != PerformanceStatus.COMPLETED) {
            panel.add(new JLabel("Mark this event completed to fill out its post-performance reflection.",
                    JLabel.CENTER), BorderLayout.CENTER);
            return panel;
        }
        PerformanceReflection reflection = event.reflection();
        JSpinner rating = new JSpinner(new SpinnerNumberModel(reflection.rating(), 0, 5, 1));
        JTextArea wentWell = area(reflection.wentWell());
        JTextArea improve = area(reflection.improve());
        JTextArea costume = area(reflection.costumeJewelryIssues());
        JTextArea music = area(reflection.musicTechIssues());
        JTextArea feedback = area(reflection.feedback());
        JTextArea next = area(reflection.nextTime());
        JTextArea media = area(reflection.mediaNotes());
        JPanel fields = new JPanel(new GridLayout(0, 2, 6, 6));
        addField(fields, "Overall rating (1–5; 0 = not rated)", rating);
        addField(fields, "What went well", new JScrollPane(wentWell));
        addField(fields, "What I'd improve", new JScrollPane(improve));
        addField(fields, "Costume / jewelry issues", new JScrollPane(costume));
        addField(fields, "Music / tech issues", new JScrollPane(music));
        addField(fields, "Guru / audience feedback", new JScrollPane(feedback));
        addField(fields, "What to do differently next time", new JScrollPane(next));
        addField(fields, "Photo / video links or notes", new JScrollPane(media));
        panel.add(new JScrollPane(fields), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(button("Save reflection", () -> {
            reflection.setRating((Integer) rating.getValue());
            reflection.setWentWell(wentWell.getText());
            reflection.setImprove(improve.getText());
            reflection.setCostumeJewelryIssues(costume.getText());
            reflection.setMusicTechIssues(music.getText());
            reflection.setFeedback(feedback.getText());
            reflection.setNextTime(next.getText());
            reflection.setMediaNotes(media.getText());
            persistAndRefresh();
        }));
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    // Show one event's show-day tasks, schedule spreadsheet, and dance running order.
    private void renderDayOf() {
        dayOfContent.removeAll();
        PerformanceEvent event = (PerformanceEvent) dayOfEvent.getSelectedItem();
        if (event == null) {
            dayOfContent.add(new JLabel("No performance events yet. Add an event to see its day-of plan.",
                    JLabel.CENTER), BorderLayout.CENTER);
            dayOfContent.revalidate(); dayOfContent.repaint(); return;
        }
        JPanel content = new JPanel(new BorderLayout(8, 8));
        PerformanceCountdown countdown = manager.countdown(event, java.time.LocalDateTime.now());
        JLabel heading = new JLabel("<html><h2>" + escape(event.title()) + " · " + event.date()
                + "</h2><b>" + countdown.label() + "</b><br>Call time: "
                + (event.callTime() == null ? "not set" : event.callTime())
                + " · Show time: " + (event.showTime() == null ? "not set" : event.showTime())
                + "<br>Venue: " + escape(event.venue()) + " · Estimated runtime: "
                + event.estimatedRuntime() + "</html>");
        content.add(heading, BorderLayout.NORTH);
        JPanel tasks = titled("Day-of checklist");
        JPanel taskRows = new JPanel();
        taskRows.setLayout(new javax.swing.BoxLayout(taskRows, javax.swing.BoxLayout.Y_AXIS));
        List<ChecklistItem> dayItems = event.checklist().stream()
                .filter(item -> item.dueDate(event.date()).equals(event.date())).toList();
        if (dayItems.isEmpty()) taskRows.add(new JLabel("No checklist items are scheduled for show day."));
        for (ChecklistItem item : dayItems) {
            JCheckBox task = new JCheckBox(item.title()
                    + (item.dueTime() == null ? "" : " · " + item.dueTime()), item.isDone());
            task.setOpaque(true);
            boolean highlighted = RecentEditHighlights.isHighlighted(item);
            task.setBackground(highlighted ? RecentEditHighlights.HIGHLIGHT_COLOR : BURGUNDY);
            task.setForeground(highlighted ? DEEP_BURGUNDY : CREAM);
            task.getAccessibleContext().setAccessibleName("Day-of task: " + item.title());
            task.addActionListener(action -> {
                item.setDone(task.isSelected());
                persistAndRefresh();
            });
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(true);
            row.setBackground(highlighted ? RecentEditHighlights.HIGHLIGHT_COLOR : BURGUNDY);
            row.setBorder(highlighted
                    ? BorderFactory.createLineBorder(RecentEditHighlights.HIGHLIGHT_COLOR, 2)
                    : BorderFactory.createEmptyBorder(2, 2, 2, 2));
            row.add(task, BorderLayout.CENTER);
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
            actions.setOpaque(false);
            actions.add(button("Edit", () -> editChecklistItem(event, item)));
            actions.add(button("Remove", () -> {
                event.removeChecklistItem(item.id());
                persistAndRefresh();
            }));
            row.add(actions, BorderLayout.EAST);
            taskRows.add(row);
        }
        tasks.add(new JScrollPane(taskRows), BorderLayout.CENTER);
        tasks.add(button("Add day-of task", () -> editChecklistItem(event, null)), BorderLayout.SOUTH);

        JTabbedPane dayOfSections = new JTabbedPane();
        dayOfSections.addTab("Day-of checklist", tasks);
        dayOfSections.addTab("Run of Show", buildRunOfShowPanel(event));
        dayOfSections.addTab("Margam running order", buildMargamRunningOrderPanel(event));
        content.add(dayOfSections, BorderLayout.CENTER);
        dayOfContent.add(content, BorderLayout.CENTER);
        dayOfContent.revalidate(); dayOfContent.repaint();
        applyTheme(dayOfContent);
    }

    // Bind an editable Swing table to the per-event run-of-show rows and column definitions.
    private JPanel buildRunOfShowPanel(PerformanceEvent event) {
        RunOfShowTableModel model = new RunOfShowTableModel(event);
        JTable table = new JTable(model);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setCellSelectionEnabled(true);
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        configureRunOfShowColumns(table);

        JPanel panel = new JPanel(new BorderLayout(6, 6));
        panel.add(new JLabel("Edit cells directly; changes save when you finish. Add or delete columns with the buttons below."),
                BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(button("Add row", () -> {
            if (!finishTableEditing(table)) return;
            int row = model.addRow();
            table.setRowSelectionInterval(row, row);
            table.scrollRectToVisible(table.getCellRect(row, 0, true));
        }));
        actions.add(button("Remove selected row", () -> {
            if (!finishTableEditing(table)) return;
            int row = table.getSelectedRow();
            if (row >= 0) model.removeRow(row);
        }));
        actions.add(button("Move up", () -> {
            if (!finishTableEditing(table)) return;
            int row = table.getSelectedRow();
            if (row > 0) {
                model.moveRow(row, row - 1);
                table.setRowSelectionInterval(row - 1, row - 1);
            }
        }));
        actions.add(button("Move down", () -> {
            if (!finishTableEditing(table)) return;
            int row = table.getSelectedRow();
            if (row >= 0 && row < model.getRowCount() - 1) {
                model.moveRow(row, row + 1);
                table.setRowSelectionInterval(row + 1, row + 1);
            }
        }));
        actions.add(button("Add column", () -> {
            if (!finishTableEditing(table)) return;
            String name = JOptionPane.showInputDialog(this, "New column name:",
                    "Add Run-of-Show Column", JOptionPane.PLAIN_MESSAGE);
            if (name == null) return;
            try {
                int column = model.addColumn(name);
                configureRunOfShowColumns(table);
                table.setColumnSelectionInterval(column, column);
            } catch (IllegalArgumentException ex) {
                error(ex.getMessage());
            }
        }));
        actions.add(button("Delete selected column", () -> {
            if (!finishTableEditing(table)) return;
            int column = table.getSelectedColumn();
            if (column < 0) {
                error("Select a cell in the column you want to delete.");
                return;
            }
            if (model.getColumnCount() == 1) {
                error("The Run of Show must have at least one column.");
                return;
            }
            String columnName = model.getColumnName(column);
            if (JOptionPane.showConfirmDialog(this,
                    "Delete the \"" + columnName + "\" column and all its cell values?",
                    "Delete Run-of-Show Column", JOptionPane.YES_NO_OPTION)
                    != JOptionPane.YES_OPTION) return;
            model.removeColumn(column);
            configureRunOfShowColumns(table);
        }));
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private void configureRunOfShowColumns(JTable table) {
        int[] defaultWidths = {100, 95, 125, 220, 130, 110, 125, 130, 75, 120, 220};
        for (int i = 0; i < table.getColumnCount(); i++) {
            int width = i < defaultWidths.length ? defaultWidths[i] : 150;
            table.getColumnModel().getColumn(i).setPreferredWidth(width);
        }
    }

    private JPanel buildMargamRunningOrderPanel(PerformanceEvent event) {
        JPanel runningOrder = titled("Margam running order");
        DefaultListModel<String> orderModel = new DefaultListModel<>();
        for (int i = 0; i < event.margamOrder().size(); i++) {
            MargamPiece piece = event.margamOrder().get(i);
            orderModel.addElement(String.format("%02d  %s  ·  %d min  ·  %s / %s", i + 1,
                    piece.name(), piece.duration().toMinutes(),
                    piece.raga().isBlank() ? "raga —" : piece.raga(),
                    piece.tala().isBlank() ? "tala —" : piece.tala()));
        }
        if (orderModel.isEmpty()) orderModel.addElement("Add margam pieces to create a running order.");
        runningOrder.add(new JScrollPane(new JList<>(orderModel)), BorderLayout.CENTER);
        return runningOrder;
    }

    private boolean finishTableEditing(JTable table) {
        return !table.isEditing() || table.getCellEditor().stopCellEditing();
    }

    private void saveRunOfShow() {
        try {
            PerformanceStore.save(DATA_FILE, manager);
        } catch (IOException ex) {
            error("Could not save performance planner data: " + ex.getMessage());
        }
    }

    // Table-model adapter: every cell or structure edit is immediately written to the event store.
    private final class RunOfShowTableModel extends javax.swing.table.AbstractTableModel {
        private static final long serialVersionUID = 1L;
        private final PerformanceEvent event;

        private RunOfShowTableModel(PerformanceEvent event) {
            this.event = event;
        }

        @Override public int getRowCount() {
            return event.runOfShow().size();
        }

        @Override public int getColumnCount() {
            return event.runOfShowColumns().size();
        }

        @Override public String getColumnName(int column) {
            return event.runOfShowColumns().get(column);
        }

        @Override public Object getValueAt(int rowIndex, int columnIndex) {
            return event.runOfShow().get(rowIndex).valueAt(columnIndex);
        }

        @Override public boolean isCellEditable(int rowIndex, int columnIndex) {
            return true;
        }

        @Override public void setValueAt(Object value, int rowIndex, int columnIndex) {
            event.runOfShow().get(rowIndex).setValueAt(columnIndex,
                    value == null ? "" : value.toString());
            fireTableCellUpdated(rowIndex, columnIndex);
            saveRunOfShow();
        }

        private int addRow() {
            int row = event.runOfShow().size();
            event.addRunOfShowEntry();
            fireTableRowsInserted(row, row);
            saveRunOfShow();
            return row;
        }

        private int addColumn(String name) {
            int column = event.addRunOfShowColumn(name);
            fireTableStructureChanged();
            saveRunOfShow();
            return column;
        }

        private void removeColumn(int column) {
            event.removeRunOfShowColumn(column);
            fireTableStructureChanged();
            saveRunOfShow();
        }

        private void removeRow(int row) {
            event.removeRunOfShowEntry(row);
            fireTableRowsDeleted(row, row);
            saveRunOfShow();
        }

        private void moveRow(int fromIndex, int toIndex) {
            event.moveRunOfShowEntry(fromIndex, toIndex);
            fireTableRowsUpdated(Math.min(fromIndex, toIndex), Math.max(fromIndex, toIndex));
            saveRunOfShow();
        }
    }

    // Draw the month view and its show/deadline summaries from manager calendar entries.
    private void renderCalendar() {
        calendarMonthLabel.setText(calendarMonth.getMonth() + " " + calendarMonth.getYear());
        calendarContent.removeAll();
        JPanel days = new JPanel(new GridLayout(0, 7, 3, 3));
        for (String day : new String[]{"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"})
            days.add(new JLabel(day, JLabel.CENTER));
        int blanks = calendarMonth.atDay(1).getDayOfWeek().getValue() - 1;
        for (int i = 0; i < blanks; i++) days.add(new JLabel(""));
        for (int day = 1; day <= calendarMonth.lengthOfMonth(); day++) {
            LocalDate date = calendarMonth.atDay(day);
            List<PerformanceCalendarEntry> entries = manager.getCalendarEntries(date, date);
            long shows = entries.stream().filter(entry -> entry.type()
                    == PerformanceCalendarEntry.EntryType.PERFORMANCE).count();
            long due = entries.size() - shows;
            JButton cell = new JButton("<html><center>" + day + "<br>"
                    + (shows > 0 ? shows + " show " : "") + (due > 0 ? due + " due" : "")
                    + "</center></html>");
            cell.setToolTipText(entries.stream().map(entry -> (entry.type()
                    == PerformanceCalendarEntry.EntryType.PERFORMANCE ? "SHOW: " : "DUE: ")
                    + entry.title() + (entry.overdue() ? " (overdue)" : "")).reduce((a, b) -> a + "; " + b)
                    .orElse(date.toString()));
            cell.setBackground(shows > 0 ? GOLD : BURGUNDY);
            cell.setForeground(shows > 0 ? DEEP_BURGUNDY : CREAM);
            days.add(cell);
        }
        calendarContent.add(days, BorderLayout.CENTER);
        JTextArea agenda = new JTextArea();
        agenda.setEditable(false);
        List<PerformanceCalendarEntry> monthEntries = manager.getCalendarEntries(calendarMonth.atDay(1),
                calendarMonth.atEndOfMonth());
        StringBuilder text = new StringBuilder("Agenda · shows and checklist due dates\n");
        monthEntries.stream().sorted(java.util.Comparator.comparing(PerformanceCalendarEntry::date)
                .thenComparing(entry -> entry.time() == null ? LocalTime.MIN : entry.time()))
                .forEach(entry -> text.append(entry.date()).append(entry.time() == null ? "" : " " + entry.time())
                        .append(" · ").append(entry.type() == PerformanceCalendarEntry.EntryType.PERFORMANCE
                                ? "[SHOW] " : entry.overdue() ? "[OVERDUE] " : "[CHECKLIST] ")
                        .append(entry.title()).append(entry.completed() ? " · done" : "").append('\n'));
        agenda.setText(text.toString());
        agenda.setCaretPosition(0);
        calendarContent.add(new JScrollPane(agenda), BorderLayout.SOUTH);
        calendarContent.revalidate(); calendarContent.repaint();
        applyTheme(calendarContent);
    }

    private void refreshDayOfEvents() {
        String selectedId = dayOfEvent.getSelectedItem() instanceof PerformanceEvent event ? event.id() : null;
        List<PerformanceEvent> upcoming = manager.events().stream()
                .filter(event -> event.status() == PerformanceStatus.UPCOMING)
                .sorted(java.util.Comparator.comparing(PerformanceEvent::date)).toList();
        dayOfEvent.setModel(new DefaultComboBoxModel<>(upcoming.toArray(PerformanceEvent[]::new)));
        if (selectedId != null) {
            for (int i = 0; i < dayOfEvent.getItemCount(); i++)
                if (dayOfEvent.getItemAt(i).id().equals(selectedId)) dayOfEvent.setSelectedIndex(i);
        }
        if (dayOfEvent.getSelectedIndex() < 0 && dayOfEvent.getItemCount() > 0) dayOfEvent.setSelectedIndex(0);
        renderDayOf();
    }

    private void refreshTemplateItems() {
        templateModel.clear();
        PerformanceEventType type = (PerformanceEventType) templateType.getSelectedItem();
        if (type != null) manager.template(type).items().forEach(templateModel::addElement);
    }

    private void createEvent() {
        JTextField title = new JTextField();
        JComboBox<PerformanceEventType> type = new JComboBox<>(PerformanceEventType.values());
        JTextField date = new JTextField(LocalDate.now().plusDays(30).toString());
        JTextField callTime = new JTextField();
        JTextField showTime = new JTextField();
        JTextField venue = new JTextField();
        JTextArea notes = new JTextArea(3, 22);
        JPanel fields = form(new String[]{"Title", "Event type", "Show date (YYYY-MM-DD)",
                "Call time (optional HH:MM)", "Show time (optional HH:MM)", "Venue", "Notes"},
                title, type, date, callTime, showTime, venue, new JScrollPane(notes));
        if (JOptionPane.showConfirmDialog(this, fields, "Create performance event",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            PerformanceEvent event = manager.createEvent(title.getText(),
                    (PerformanceEventType) type.getSelectedItem(), LocalDate.parse(date.getText().trim()),
                    parseOptionalTime(callTime.getText()), parseOptionalTime(showTime.getText()),
                    venue.getText(), notes.getText());
            selectedEventId = event.id();
            persistAndRefresh();
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            error("Enter an event title, valid date, and valid optional times. " + ex.getMessage());
        }
    }

    private void editEvent(PerformanceEvent event) {
        if (event == null) { error("Select an event first."); return; }
        JTextField title = new JTextField(event.title());
        JTextField date = new JTextField(event.date().toString());
        JTextField call = new JTextField(event.callTime() == null ? "" : event.callTime().toString());
        JTextField show = new JTextField(event.showTime() == null ? "" : event.showTime().toString());
        JTextField venue = new JTextField(event.venue());
        JTextArea notes = new JTextArea(event.notes(), 3, 22);
        JPanel fields = form(new String[]{"Title", "Show date (YYYY-MM-DD)", "Call time (optional HH:MM)",
                "Show time (optional HH:MM)", "Venue", "Notes"},
                title, date, call, show, venue, new JScrollPane(notes));
        if (JOptionPane.showConfirmDialog(this, fields, "Edit performance event",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            event.setTitle(title.getText());
            event.setDate(LocalDate.parse(date.getText().trim()));
            event.setCallTime(parseOptionalTime(call.getText()));
            event.setShowTime(parseOptionalTime(show.getText()));
            event.setVenue(venue.getText());
            event.setNotes(notes.getText());
            persistAndRefresh();
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            error("Check the event title, date, and optional times (HH:MM). " + ex.getMessage());
        }
    }

    private void toggleCompleted() {
        PerformanceEvent event = selectedEvent();
        if (event == null) return;
        manager.markCompleted(event.id(), event.status() != PerformanceStatus.COMPLETED);
        persistAndRefresh();
    }

    private void deleteEvent() {
        PerformanceEvent event = selectedEvent();
        if (event == null) return;
        if (JOptionPane.showConfirmDialog(this, "Delete \"" + event.title() + "\" and its plan?",
                "Delete event", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        manager.removeEvent(event.id());
        selectedEventId = null;
        persistAndRefresh();
    }

    private void addTemplateItem() {
        editTemplateItem(null);
    }

    private void editTemplateItem() {
        editTemplateItem(templateList.getSelectedValue());
    }

    private void editTemplateItem(ChecklistTemplateItem item) {
        ChecklistTemplate template = manager.template((PerformanceEventType) templateType.getSelectedItem());
        JTextField title = new JTextField(item == null ? "" : item.title());
        JComboBox<ChecklistCategory> category = new JComboBox<>(ChecklistCategory.values());
        if (item != null) category.setSelectedItem(item.category());
        JSpinner offset = new JSpinner(new SpinnerNumberModel(item == null ? 0 : item.dueOffsetDays(), -3650, 3650, 1));
        JPanel fields = form(new String[]{"Title", "Category", "Due offset days"}, title, category, offset);
        if (JOptionPane.showConfirmDialog(this, fields, item == null ? "Add template item" : "Edit template item",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            if (item == null) template.addItem(title.getText(), (ChecklistCategory) category.getSelectedItem(),
                    (Integer) offset.getValue());
            else {
                item.setTitle(title.getText());
                item.setCategory((ChecklistCategory) category.getSelectedItem());
                item.setDueOffsetDays((Integer) offset.getValue());
            }
            if (persistAndRefresh() && item != null) {
                RecentEditHighlights.mark(item, this::refreshTemplateItems);
                refreshTemplateItems();
            }
        } catch (IllegalArgumentException ex) { error(ex.getMessage()); }
    }

    private void removeTemplateItem() {
        List<ChecklistTemplateItem> selected = templateList.getSelectedValuesList();
        if (selected.isEmpty()) return;
        ChecklistTemplate template = manager.template((PerformanceEventType) templateType.getSelectedItem());
        selected.forEach(item -> template.removeItem(item.id()));
        persistAndRefresh();
    }

    private void moveTemplateItem(int offset) {
        List<ChecklistTemplateItem> selected = templateList.getSelectedValuesList();
        if (selected.isEmpty()) return;
        ChecklistTemplate template = manager.template((PerformanceEventType) templateType.getSelectedItem());
        List<ChecklistTemplateItem> orderedSelection = new ArrayList<>(selected);
        orderedSelection.sort(java.util.Comparator.comparingInt(template.items()::indexOf));
        if (offset > 0) java.util.Collections.reverse(orderedSelection);
        List<String> selectedIds = selected.stream().map(ChecklistTemplateItem::id).toList();
        for (ChecklistTemplateItem item : orderedSelection) {
            int index = template.items().indexOf(item);
            int target = index + offset;
            if (target >= 0 && target < template.items().size()) template.moveItem(item.id(), target);
        }
        persistAndRefresh();
        List<Integer> selectedIndices = new ArrayList<>();
        for (int i = 0; i < templateModel.size(); i++) {
            if (selectedIds.contains(templateModel.get(i).id())) selectedIndices.add(i);
        }
        templateList.setSelectedIndices(selectedIndices.stream().mapToInt(Integer::intValue).toArray());
    }

    // Save shared performance data and rebuild panels only after the save succeeds.
    private boolean persistAndRefresh() {
        try {
            PerformanceStore.save(DATA_FILE, manager);
            refreshAll();
            if (calendarWindow != null) calendarWindow.refreshPerformanceCalendar();
            return true;
        } catch (IOException ex) {
            error("Could not save performance planner data: " + ex.getMessage());
            return false;
        }
    }

    private void highlightChecklistItem(ChecklistItem item) {
        RecentEditHighlights.mark(item, () -> {
            renderEventDetails();
            renderDayOf();
        });
        renderEventDetails();
        renderDayOf();
    }

    private PerformanceEvent selectedEvent() {
        if (selectedEventId == null) return null;
        return manager.events().stream().filter(event -> event.id().equals(selectedEventId)).findFirst().orElse(null);
    }

    private void applyTheme(java.awt.Component component) {
        if (component instanceof JPanel panel) {
            panel.setBackground(BURGUNDY);
            panel.setOpaque(true);
            if (panel.getBorder() instanceof javax.swing.border.TitledBorder border)
                border.setTitleColor(GOLD);
        }
        else if (component instanceof JLabel label) label.setForeground(CREAM);
        else if (component instanceof JButton button) {
            button.setBackground(BURGUNDY); button.setForeground(GOLD); button.setOpaque(true);
        } else if (component instanceof JCheckBox checkBox) {
            boolean highlighted = checkBox.getAccessibleContext().getAccessibleName() != null
                    && checkBox.getAccessibleContext().getAccessibleName().startsWith("Day-of task: ");
            checkBox.setBackground(highlighted ? RecentEditHighlights.HIGHLIGHT_COLOR : BURGUNDY);
            checkBox.setForeground(highlighted ? DEEP_BURGUNDY : CREAM);
            checkBox.setOpaque(true);
        } else if (component instanceof JTextField field) {
            field.setBackground(CREAM); field.setForeground(DEEP_BURGUNDY);
        } else if (component instanceof JTextArea area) {
            area.setBackground(CREAM); area.setForeground(DEEP_BURGUNDY);
        } else if (component instanceof JComboBox<?> comboBox) {
            comboBox.setBackground(CREAM); comboBox.setForeground(DEEP_BURGUNDY);
        } else if (component instanceof JSpinner spinner) {
            spinner.setBackground(CREAM); spinner.setForeground(DEEP_BURGUNDY);
        } else if (component instanceof JProgressBar progress) {
            progress.setBackground(BURGUNDY); progress.setForeground(GOLD);
        } else if (component instanceof JTable table) {
            table.setBackground(CREAM); table.setForeground(DEEP_BURGUNDY);
            table.getTableHeader().setBackground(BURGUNDY);
            table.getTableHeader().setForeground(GOLD);
        } else if (component instanceof JList<?> list) {
            list.setBackground(BURGUNDY); list.setForeground(CREAM);
        } else if (component instanceof JScrollPane scroll) scroll.getViewport().setBackground(BURGUNDY);
        if (component instanceof java.awt.Container container)
            for (java.awt.Component child : container.getComponents()) applyTheme(child);
    }

    private <T> void enableClickToToggleSelection(JList<T> list) {
        list.setSelectionModel(new ClickToggleSelectionModel());
    }

    private JButton button(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(event -> action.run());
        button.getAccessibleContext().setAccessibleName(text);
        return button;
    }

    private JPanel titled(String title) {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(BorderFactory.createTitledBorder(title));
        return panel;
    }

    private JPanel form(String[] labels, java.awt.Component... fields) {
        JPanel panel = new JPanel(new GridLayout(labels.length, 2, 5, 5));
        for (int i = 0; i < labels.length; i++) {
            panel.add(new JLabel(labels[i]));
            panel.add(fields[i]);
        }
        return panel;
    }

    private void addField(JPanel panel, String label, java.awt.Component field) {
        panel.add(new JLabel(label));
        panel.add(field);
    }

    private JTextArea area(String value) {
        JTextArea area = new JTextArea(value, 3, 24);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        return area;
    }

    private LocalTime parseOptionalTime(String value) {
        if (value == null || value.isBlank()) return null;
        try { return LocalTime.parse(value.trim()); }
        catch (DateTimeParseException ex) { throw new IllegalArgumentException("Invalid time: " + value, ex); }
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(this, message, "Performance Planner", JOptionPane.ERROR_MESSAGE);
    }

    private String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private record CostumeOption(String id, String label) {
        @Override public String toString() { return label; }
    }

    private static final class ClickToggleSelectionModel extends DefaultListSelectionModel {
        private static final long serialVersionUID = 1L;

        ClickToggleSelectionModel() {
            setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        }

        @Override
        public void setSelectionInterval(int index0, int index1) {
            if (index0 < 0 || index1 < 0 || index0 != index1) {
                super.setSelectionInterval(index0, index1);
            } else if (isSelectedIndex(index0)) {
                super.removeSelectionInterval(index0, index1);
            } else {
                super.addSelectionInterval(index0, index1);
            }
        }
    }

    private static final class CostumeTableModel extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        private final List<PieceRow> rows = new ArrayList<>();
        CostumeTableModel(List<PerformanceCostume.CostumePiece> pieces) {
            for (PerformanceCostume.CostumePiece piece : pieces) rows.add(new PieceRow(piece.name(), piece.isPacked()));
        }
        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return 2; }
        @Override public String getColumnName(int column) { return column == 0 ? "Piece" : "Packed"; }
        @Override public Class<?> getColumnClass(int column) { return column == 0 ? String.class : Boolean.class; }
        @Override public boolean isCellEditable(int row, int column) { return true; }
        @Override public Object getValueAt(int row, int column) { return column == 0 ? rows.get(row).name : rows.get(row).packed; }
        @Override public void setValueAt(Object value, int row, int column) {
            if (column == 0) rows.get(row).name = String.valueOf(value);
            else rows.get(row).packed = (Boolean) value;
            fireTableCellUpdated(row, column);
        }
        void addPiece() { rows.add(new PieceRow("New piece", false)); fireTableRowsInserted(rows.size() - 1, rows.size() - 1); }
        void removePieces(int[] selectedRows) {
            if (selectedRows.length == 0) return;
            int[] descending = selectedRows.clone();
            java.util.Arrays.sort(descending);
            for (int i = descending.length - 1; i >= 0; i--) {
                int row = descending[i];
                if (row >= 0 && row < rows.size()) {
                    rows.remove(row);
                    fireTableRowsDeleted(row, row);
                }
            }
        }
        void applyTo(PerformanceCostume costume) {
            if (rows.stream().anyMatch(row -> row.name == null || row.name.isBlank()))
                throw new IllegalArgumentException("Costume piece names cannot be blank.");
            for (PerformanceCostume.CostumePiece existing : costume.pieces()) costume.removePiece(existing.id());
            for (PieceRow row : rows) costume.addPiece(row.name).setPacked(row.packed);
        }
        private static final class PieceRow {
            String name;
            boolean packed;
            PieceRow(String name, boolean packed) { this.name = name; this.packed = packed; }
        }
    }
}
