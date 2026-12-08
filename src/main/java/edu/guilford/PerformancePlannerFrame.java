package edu.guilford;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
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

public final class PerformancePlannerFrame extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final Color BURGUNDY = new Color(104, 18, 52);
    private static final Color DEEP_BURGUNDY = new Color(62, 10, 32);
    private static final Color GOLD = new Color(212, 175, 55);
    private static final Color CREAM = new Color(255, 248, 235);
    private static final Path DATA_FILE = Path.of("performance-planner-data.bin");
    private static final Path MUSIC_DIRECTORY = Path.of("performance-music");

    private final PerformanceManager manager;
    private final DefaultListModel<PerformanceEvent> eventsModel = new DefaultListModel<>();
    private final JList<PerformanceEvent> eventsList = new JList<>(eventsModel);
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
    private final Timer countdownTimer;

    public PerformancePlannerFrame(PerformanceManager manager) {
        super("Performance Planner");
        this.manager = manager;
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(480, 520));
        setSize(1100, 760);
        setLocationRelativeTo(null);
        setContentPane(pages);
        pages.addTab("Events", buildEventsPage());
        pages.addTab("Day-of", buildDayOfPage());
        pages.addTab("Calendar", buildCalendarPage());
        pages.addTab("Checklist templates", buildTemplatesPage());
        eventsList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                PerformanceEvent selected = eventsList.getSelectedValue();
                selectedEventId = selected == null ? null : selected.id();
                renderEventDetails();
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
    }

    private JPanel buildEventsPage() {
        JPanel page = new JPanel(new BorderLayout(8, 8));
        JPanel eventPane = new JPanel(new BorderLayout(4, 4));
        eventPane.setBorder(BorderFactory.createTitledBorder("Performance events"));
        eventsList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        eventsList.setCellRenderer((list, value, index, selected, focused) -> {
            JLabel label = new JLabel("<html><b>" + escape(value.title()) + "</b><br>"
                    + value.eventType() + " · " + value.date() + " · " + value.status() + "</html>");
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
        templateList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        templateList.setCellRenderer((list, value, index, selected, focused) -> {
            JLabel label = new JLabel(value.dueOffsetDays() + " days · " + value.category()
                    + " · " + value.title());
            label.setOpaque(true);
            label.setBackground(selected ? GOLD : BURGUNDY);
            label.setForeground(selected ? DEEP_BURGUNDY : CREAM);
            label.setBorder(BorderFactory.createEmptyBorder(5, 7, 5, 7));
            return label;
        });
        page.add(new JScrollPane(templateList), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(button("Add item", this::addTemplateItem));
        actions.add(button("Edit item", this::editTemplateItem));
        actions.add(button("Remove item", this::removeTemplateItem));
        actions.add(button("Move up", () -> moveTemplateItem(-1)));
        actions.add(button("Move down", () -> moveTemplateItem(1)));
        page.add(actions, BorderLayout.SOUTH);
        return page;
    }

    private void refreshAll() {
        String preserve = selectedEventId;
        eventsModel.clear();
        manager.events().stream().sorted(java.util.Comparator.comparing(PerformanceEvent::date)
                .thenComparing(PerformanceEvent::title)).forEach(eventsModel::addElement);
        if (preserve != null) {
            for (int i = 0; i < eventsModel.size(); i++) {
                if (eventsModel.get(i).id().equals(preserve)) {
                    eventsList.setSelectedIndex(i);
                    break;
                }
            }
        }
        if (eventsList.getSelectedIndex() < 0 && !eventsModel.isEmpty()) eventsList.setSelectedIndex(0);
        refreshDayOfEvents();
        refreshTemplateItems();
        renderEventDetails();
        renderCalendar();
        applyTheme(pages);
    }

    private void renderEventDetails() {
        int selectedTab = 0;
        java.awt.Component currentDetails = ((BorderLayout) eventDetails.getLayout())
                .getLayoutComponent(BorderLayout.CENTER);
        if (currentDetails instanceof JTabbedPane currentTabs) selectedTab = currentTabs.getSelectedIndex();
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
        tabs.addTab("Music & logistics", buildMusicLogisticsPanel(event));
        tabs.addTab("Reflection", buildReflectionPanel(event));
        tabs.setSelectedIndex(Math.min(selectedTab, tabs.getTabCount() - 1));
        eventDetails.add(tabs, BorderLayout.CENTER);
        eventDetails.revalidate();
        eventDetails.repaint();
        applyTheme(eventDetails);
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
        list.setCellRenderer((items, item, index, selected, focused) -> {
            String check = item.isDone() ? "✓" : "○";
            JLabel label = new JLabel(check + "  " + item.dueDate(event.date()) + " · "
                    + item.category() + " · " + item.title());
            label.setOpaque(true);
            label.setBackground(selected ? GOLD : BURGUNDY);
            label.setForeground(selected ? DEEP_BURGUNDY : item.isDone() ? Color.LIGHT_GRAY : CREAM);
            label.setBorder(BorderFactory.createEmptyBorder(5, 7, 5, 7));
            return label;
        });
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(button("Add", () -> { editChecklistItem(event, null); }));
        actions.add(button("Toggle done", () -> {
            ChecklistItem item = list.getSelectedValue();
            if (item != null) { item.setDone(!item.isDone()); persistAndRefresh(); }
        }));
        actions.add(button("Edit", () -> editChecklistItem(event, list.getSelectedValue())));
        actions.add(button("Remove", () -> {
            ChecklistItem item = list.getSelectedValue();
            if (item != null) { event.removeChecklistItem(item.id()); persistAndRefresh(); }
        }));
        panel.add(actions, BorderLayout.SOUTH);
        list.getInputMap().put(javax.swing.KeyStroke.getKeyStroke("SPACE"), "toggle");
        list.getActionMap().put("toggle", new javax.swing.AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent action) {
                ChecklistItem item = list.getSelectedValue();
                if (item != null) { item.setDone(!item.isDone()); persistAndRefresh(); }
            }
        });
        return panel;
    }

    private void editChecklistItem(PerformanceEvent event, ChecklistItem existing) {
        JTextField title = new JTextField(existing == null ? "" : existing.title());
        JComboBox<ChecklistCategory> category = new JComboBox<>(ChecklistCategory.values());
        if (existing != null) category.setSelectedItem(existing.category());
        JSpinner offset = new JSpinner(new SpinnerNumberModel(existing == null ? 0
                : existing.dueOffsetDays(), -3650, 3650, 1));
        JTextField time = new JTextField(existing == null || existing.dueTime() == null
                ? "" : existing.dueTime().toString());
        JTextArea notes = new JTextArea(existing == null ? "" : existing.notes(), 3, 22);
        JPanel fields = form(new String[]{"Title", "Category", "Due offset days", "Due time (optional)", "Notes"},
                title, category, offset, time, new JScrollPane(notes));
        if (JOptionPane.showConfirmDialog(this, fields, existing == null ? "Add checklist item" : "Edit checklist item",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            if (existing == null) {
                ChecklistItem item = new ChecklistItem(title.getText(), (ChecklistCategory) category.getSelectedItem(),
                        (Integer) offset.getValue(), event.checklist().size());
                item.setDueTime(parseOptionalTime(time.getText()));
                item.setNotes(notes.getText());
                event.addChecklistItem(item);
            } else {
                existing.setTitle(title.getText());
                existing.setCategory((ChecklistCategory) category.getSelectedItem());
                existing.setDueOffsetDays((Integer) offset.getValue());
                existing.setDueTime(parseOptionalTime(time.getText()));
                existing.setNotes(notes.getText());
            }
            persistAndRefresh();
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            error("Enter a title and a valid optional time (HH:MM). " + ex.getMessage());
        }
    }

    private JPanel buildCostumesJewelryPanel(PerformanceEvent event) {
        JPanel panel = new JPanel(new GridLayout(1, 2, 8, 8));
        DefaultListModel<PerformanceCostume> costumes = new DefaultListModel<>();
        event.costumes().forEach(costumes::addElement);
        JList<PerformanceCostume> costumeList = new JList<>(costumes);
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
        JPanel costumeActions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        costumeActions.add(button("Add", () -> addCostume(event)));
        costumeActions.add(button("Edit pieces / worn pieces", () -> editCostume(event, costumeList.getSelectedValue())));
        costumeActions.add(button("Remove", () -> {
            PerformanceCostume selected = costumeList.getSelectedValue();
            if (selected != null) { event.removeCostume(selected.id()); persistAndRefresh(); }
        }));
        costumePanel.add(costumeActions, BorderLayout.SOUTH);

        DefaultListModel<JewelryItem> jewelryModel = new DefaultListModel<>();
        event.jewelry().forEach(jewelryModel::addElement);
        JList<JewelryItem> jewelryList = new JList<>(jewelryModel);
        jewelryList.setCellRenderer((list, item, index, selected, focused) -> {
            JLabel label = new JLabel((item.isPacked() ? "✓ " : "○ ") + item.name() + " ×" + item.quantity()
                    + (item.notes().isBlank() ? "" : " · " + item.notes()));
            label.setOpaque(true); label.setBackground(selected ? GOLD : BURGUNDY);
            label.setForeground(selected ? DEEP_BURGUNDY : CREAM); label.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
            return label;
        });
        JPanel jewelryPanel = titled("Jewelry");
        jewelryPanel.add(new JScrollPane(jewelryList), BorderLayout.CENTER);
        JPanel jewelryActions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        jewelryActions.add(button("Add", () -> editJewelry(event, null)));
        jewelryActions.add(button("Edit / packed", () -> editJewelry(event, jewelryList.getSelectedValue())));
        jewelryActions.add(button("Remove", () -> {
            JewelryItem selected = jewelryList.getSelectedValue();
            if (selected != null) { event.removeJewelry(selected.id()); persistAndRefresh(); }
        }));
        jewelryPanel.add(jewelryActions, BorderLayout.SOUTH);
        panel.add(costumePanel);
        panel.add(jewelryPanel);
        return panel;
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
        DefaultListModel<MargamPiece> margamModel = new DefaultListModel<>();
        event.margamOrder().forEach(margamModel::addElement);
        JList<MargamPiece> margamList = new JList<>(margamModel);
        margamList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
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
        pieceActions.add(button("Remove selected piece", () -> tableModel.removePiece(table.getSelectedRow())));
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
        DefaultListModel<MargamPiece> model = new DefaultListModel<>();
        event.margamOrder().forEach(model::addElement);
        JList<MargamPiece> list = new JList<>(model);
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
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(button("Add piece", () -> editMargamPiece(event, null)));
        actions.add(button("Edit selected", () -> editMargamPiece(event, list.getSelectedValue())));
        actions.add(button("Remove selected", () -> {
            MargamPiece piece = list.getSelectedValue();
            if (piece != null) { event.removeMargamPiece(piece.id()); persistAndRefresh(); }
        }));
        actions.add(button("Move up", () -> moveMargam(event, list.getSelectedValue(), -1)));
        actions.add(button("Move down", () -> moveMargam(event, list.getSelectedValue(), 1)));
        actions.add(new JLabel("Estimated runtime: " + event.estimatedRuntime()));
        panel.add(actions, BorderLayout.SOUTH);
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

    private void moveMargam(PerformanceEvent event, MargamPiece piece, int offset) {
        if (piece == null) return;
        int index = event.margamOrder().indexOf(piece);
        int target = index + offset;
        if (target < 0 || target >= event.margamOrder().size()) return;
        event.moveMargamPiece(piece.id(), target);
        persistAndRefresh();
    }

    private JPanel buildMusicLogisticsPanel(PerformanceEvent event) {
        JPanel panel = new JPanel(new GridLayout(1, 2, 8, 8));
        DefaultListModel<String> musicModel = new DefaultListModel<>();
        event.musicBackups().forEach(musicModel::addElement);
        JList<String> musicList = new JList<>(musicModel);
        JPanel musicPanel = titled("MP3 music backups");
        musicPanel.add(new JScrollPane(musicList), BorderLayout.CENTER);
        JPanel musicActions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        musicActions.add(button("Import MP3", () -> importMp3(event)));
        musicActions.add(button("Remove from event", () -> {
            String path = musicList.getSelectedValue();
            if (path != null) { event.removeMusicBackup(path); persistAndRefresh(); }
        }));
        musicPanel.add(musicActions, BorderLayout.SOUTH);

        DefaultListModel<String> logisticsModel = new DefaultListModel<>();
        event.logistics().forEach(logisticsModel::addElement);
        JList<String> logisticsList = new JList<>(logisticsModel);
        JPanel logisticsPanel = titled("Logistics · who brings what");
        logisticsPanel.add(new JScrollPane(logisticsList), BorderLayout.CENTER);
        JPanel logisticsActions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        logisticsActions.add(button("Add item", () -> {
            String value = JOptionPane.showInputDialog(this, "Logistics item or who is bringing it:");
            if (value != null) {
                try { event.addLogistics(value); persistAndRefresh(); }
                catch (IllegalArgumentException ex) { error(ex.getMessage()); }
            }
        }));
        logisticsActions.add(button("Remove selected", () -> {
            String value = logisticsList.getSelectedValue();
            if (value != null) { event.removeLogistics(value); persistAndRefresh(); }
        }));
        logisticsPanel.add(logisticsActions, BorderLayout.SOUTH);
        panel.add(musicPanel); panel.add(logisticsPanel);
        return panel;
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
        actions.add(button("Add lesson to template", () -> addReflectionLesson(event, improve.getText(), next.getText())));
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private void addReflectionLesson(PerformanceEvent event, String improve, String next) {
        String lesson = JOptionPane.showInputDialog(this,
                "Lesson to add as a checklist template item:", !next.isBlank() ? next : improve);
        if (lesson == null) return;
        JComboBox<ChecklistCategory> category = new JComboBox<>(ChecklistCategory.values());
        if (JOptionPane.showConfirmDialog(this, category, "Choose category",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            manager.template(event.eventType()).addItem(lesson,
                    (ChecklistCategory) category.getSelectedItem(), -7);
            persistAndRefresh();
        } catch (IllegalArgumentException ex) { error(ex.getMessage()); }
    }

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
        JPanel center = new JPanel(new GridLayout(0, 1, 8, 8));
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
            task.setBackground(BURGUNDY);
            task.setForeground(CREAM);
            task.getAccessibleContext().setAccessibleName("Day-of task: " + item.title());
            task.addActionListener(action -> {
                item.setDone(task.isSelected());
                persistAndRefresh();
            });
            taskRows.add(task);
        }
        tasks.add(new JScrollPane(taskRows), BorderLayout.CENTER);
        JPanel runningOrder = titled("Running order");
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
        center.add(tasks); center.add(runningOrder);
        content.add(center, BorderLayout.CENTER);
        dayOfContent.add(content, BorderLayout.CENTER);
        dayOfContent.revalidate(); dayOfContent.repaint();
        applyTheme(dayOfContent);
    }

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
            persistAndRefresh();
        } catch (IllegalArgumentException ex) { error(ex.getMessage()); }
    }

    private void removeTemplateItem() {
        ChecklistTemplateItem item = templateList.getSelectedValue();
        if (item == null) return;
        manager.template((PerformanceEventType) templateType.getSelectedItem()).removeItem(item.id());
        persistAndRefresh();
    }

    private void moveTemplateItem(int offset) {
        ChecklistTemplateItem item = templateList.getSelectedValue();
        if (item == null) return;
        ChecklistTemplate template = manager.template((PerformanceEventType) templateType.getSelectedItem());
        int index = template.items().indexOf(item);
        int target = index + offset;
        if (target < 0 || target >= template.items().size()) return;
        template.moveItem(item.id(), target);
        persistAndRefresh();
        templateList.setSelectedIndex(target);
    }

    private void persistAndRefresh() {
        try {
            PerformanceStore.save(DATA_FILE, manager);
            refreshAll();
        } catch (IOException ex) {
            error("Could not save performance planner data: " + ex.getMessage());
        }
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
            checkBox.setBackground(BURGUNDY); checkBox.setForeground(CREAM); checkBox.setOpaque(true);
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
        void removePiece(int row) {
            if (row >= 0 && row < rows.size()) { rows.remove(row); fireTableRowsDeleted(row, row); }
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
