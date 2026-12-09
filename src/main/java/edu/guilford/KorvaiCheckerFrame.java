package edu.guilford;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;

/** Swing interface for checking korvais, managing saved phrases, and editing tala theory data. */
public final class KorvaiCheckerFrame extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final String[] OFFSET_UNITS = {"Matras", "Aksharas"};
    private static final Path DATA_FILE = Path.of("korvai-checker-data.bin");
    private static final Color BURGUNDY = new Color(104, 18, 52);
    private static final Color DEEP_BURGUNDY = new Color(62, 10, 32);
    private static final Color LIGHT_BURGUNDY = new Color(132, 43, 75);
    private static final Color GOLD = new Color(212, 175, 55);
    private static final Color CREAM = new Color(255, 248, 235);

    private final KorvaiManager manager;
    private final PracticePlannerFrame calendarWindow;
    private final JTabbedPane tabs = new JTabbedPane();
    private final JComboBox<TalaDefinition> talaChoice = new JComboBox<>();
    private final JComboBox<KorvaiNadai> nadaiChoice = new JComboBox<>();
    private final JComboBox<KorvaiStructureMode> modeChoice = new JComboBox<>(KorvaiStructureMode.values());
    private final JComboBox<String> offsetUnit = new JComboBox<>(OFFSET_UNITS);
    private final JSpinner offsetValue = new JSpinner(new SpinnerNumberModel(0, -100_000, 100_000, 1));
    private final JSpinner repeatCount = new JSpinner(new SpinnerNumberModel(3, 1, 10_000, 1));
    private final JSpinner gapMatras = new JSpinner(new SpinnerNumberModel(0, 0, 100_000, 1));
    private final JSpinner targetAvartanams = new JSpinner(new SpinnerNumberModel(0, 0, 10_000, 1));
    private final JTextArea phraseInput = new JTextArea(4, 50);
    private final JTextField saveName = new JTextField(22);
    private final JTextArea notesInput = new JTextArea(2, 50);
    private final JLabel resultTitle = new JLabel("Enter a phrase and select Check.", SwingConstants.CENTER);
    private final JLabel resultSummary = new JLabel(" ");
    private final JLabel resultDetail = new JLabel(" ");
    private final JTextArea resultSpans = new JTextArea(2, 70);
    private final JLabel resultSuggestion = new JLabel(" ");
    private final KorvaiGridPanel gridPanel = new KorvaiGridPanel();
    private final DefaultListModel<SavedKorvai> savedModel = new DefaultListModel<>();
    private final JList<SavedKorvai> savedList = new JList<>(savedModel);
    private final DefaultListModel<String> lexiconModel = new DefaultListModel<>();
    private final JList<String> lexiconList = new JList<>(lexiconModel);
    private final DefaultListModel<TalaDefinition> talaModel = new DefaultListModel<>();
    private final JList<TalaDefinition> talaList = new JList<>(talaModel);
    private final DefaultListModel<KorvaiNadai> nadaiModel = new DefaultListModel<>();
    private final JList<KorvaiNadai> nadaiList = new JList<>(nadaiModel);
    private final JTextField theoryName = new JTextField();
    private final JTextField angaSpec = new JTextField();
    private final JTextField nadaiName = new JTextField();
    private final JSpinner nadaiMatras = new JSpinner(new SpinnerNumberModel(4, 1, 64, 1));
    private boolean refreshing;

    public KorvaiCheckerFrame(KorvaiManager manager, PracticePlannerFrame calendarWindow) {
        super("Jathi & Korvai Checker");
        this.manager = manager;
        this.calendarWindow = calendarWindow;
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(900, 680));
        setSize(1180, 850);
        setLocationRelativeTo(calendarWindow);
        setContentPane(createContent());
        applyTheme();
        refreshTalaChoices();
        refreshNadaiChoices(null);
        refreshSavedList();
        refreshTheoryLists(null);
        refreshLexicon();
        calculate();
    }

    // Theory editor actions keep the shared manager and its dropdown choices in sync.
    private void updateSelectedNadai() {
        KorvaiNadai selected = nadaiList.getSelectedValue();
        if (selected == null) {
            showError("Select a nadai to update.");
            return;
        }
        try {
            manager.updateNadai(selected.id(), nadaiName.getText(),
                    (Integer) nadaiMatras.getValue());
            refreshNadaiList();
            nadaiList.setSelectedValue(manager.nadais().stream()
                    .filter(nadai -> nadai.id().equals(selected.id())).findFirst().orElseThrow(), true);
            refreshNadaiChoices(selected.id());
            persist();
            calculate();
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        }
    }

    private void addCustomNadai() {
        try {
            KorvaiNadai nadai = KorvaiNadai.custom(nadaiName.getText(),
                    (Integer) nadaiMatras.getValue());
            manager.addNadai(nadai);
            refreshTheoryLists(null);
            nadaiList.setSelectedValue(nadai, true);
            refreshNadaiChoices(nadai.id());
            persist();
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        }
    }

    private void removeSelectedNadai() {
        KorvaiNadai selected = nadaiList.getSelectedValue();
        if (selected == null) {
            showError("Select a nadai to remove.");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Remove " + selected.displayName() + "?",
                "Remove Nadai", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            manager.removeNadai(selected.id());
            refreshTheoryLists(null);
            nadaiChoice.setSelectedItem(null);
            refreshNadaiChoices(null);
            persist();
            calculate();
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        }
    }

    // The tabs separate calculation, saved work, and editable rhythm-theory reference data.
    private JPanel createContent() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        JPanel heading = new JPanel(new BorderLayout());
        JLabel title = new JLabel("JATHI & KORVAI CHECKER", SwingConstants.CENTER);
        title.setBorder(BorderFactory.createEmptyBorder(10, 4, 8, 4));
        heading.add(title, BorderLayout.CENTER);
        JButton back = new JButton("Back to Calendar");
        back.addActionListener(event -> {
            if (calendarWindow != null) {
                calendarWindow.setVisible(true);
                calendarWindow.toFront();
            }
            dispose();
        });
        heading.add(back, BorderLayout.WEST);
        root.add(heading, BorderLayout.NORTH);

        tabs.addTab("Check Korvai", createCheckTab());
        tabs.addTab("Saved Korvais", createSavedTab());
        tabs.addTab("Edit Theory Data", createTheoryTab());
        root.add(tabs, BorderLayout.CENTER);
        root.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));
        return root;
    }

    private JPanel createCheckTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel options = new JPanel(new GridLayout(0, 4, 6, 5));
        options.setBorder(BorderFactory.createTitledBorder("Thalam and structure"));
        addField(options, "Thalam", talaChoice);
        addField(options, "Nadai", nadaiChoice);
        addField(options, "Structure", modeChoice);
        addField(options, "Starting offset from sama (+ after, − before)", offsetValue);
        addField(options, "Offset unit", offsetUnit);
        addField(options, "Target avartanams (0 = auto)", targetAvartanams);
        addField(options, "Phrase repeats", repeatCount);
        addField(options, "Gap between repeats / parts (matras)", gapMatras);

        JPanel inputArea = new JPanel(new BorderLayout(4, 4));
        inputArea.setBorder(BorderFactory.createTitledBorder("Solkattu or matra groups"));
        phraseInput.setLineWrap(true);
        phraseInput.setWrapStyleWord(true);
        phraseInput.getAccessibleContext().setAccessibleName("Phrase or korvai segments");
        inputArea.add(new JScrollPane(phraseInput), BorderLayout.CENTER);
        JPanel inputFooter = new JPanel(new BorderLayout(4, 4));
        JLabel help = new JLabel("Examples: ta ka di mi · (ta ka di mi) x3 · explicit groups: 3 + 2 + 2"
                + " · Full korvai: one phrase per line");
        inputFooter.add(help, BorderLayout.NORTH);
        JPanel notesPanel = new JPanel(new BorderLayout(4, 2));
        notesPanel.add(new JLabel("Notes"), BorderLayout.WEST);
        notesPanel.add(new JScrollPane(notesInput), BorderLayout.CENTER);
        inputFooter.add(notesPanel, BorderLayout.CENTER);
        inputArea.add(inputFooter, BorderLayout.SOUTH);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton check = new JButton("Check + assign unknowns");
        check.addActionListener(event -> checkWithUnknownPrompts());
        JButton save = new JButton("Save korvai");
        save.addActionListener(event -> saveCurrent());
        actions.add(check);
        actions.add(new JLabel("Name"));
        actions.add(saveName);
        actions.add(save);

        JPanel north = new JPanel(new BorderLayout(5, 5));
        north.add(options, BorderLayout.NORTH);
        north.add(inputArea, BorderLayout.CENTER);
        north.add(actions, BorderLayout.SOUTH);
        panel.add(north, BorderLayout.NORTH);

        JPanel results = new JPanel();
        results.setLayout(new javax.swing.BoxLayout(results, javax.swing.BoxLayout.Y_AXIS));
        JScrollPane spanScroll = new JScrollPane(resultSpans);
        spanScroll.setPreferredSize(new Dimension(700, 85));
        spanScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 85));
        resultSpans.setEditable(false);
        resultSpans.setLineWrap(true);
        resultSpans.setWrapStyleWord(true);
        resultSpans.getAccessibleContext().setAccessibleName("Phrase repeat start and end positions");
        resultTitle.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        results.add(resultTitle);
        results.add(resultSummary);
        results.add(resultDetail);
        results.add(spanScroll);
        results.add(resultSuggestion);
        results.setBorder(BorderFactory.createTitledBorder("Result"));
        JPanel center = new JPanel(new BorderLayout(4, 4));
        center.add(results, BorderLayout.NORTH);
        center.add(gridPanel, BorderLayout.CENTER);
        panel.add(center, BorderLayout.CENTER);

        modeChoice.addActionListener(event -> updateModeControls());
        talaChoice.addActionListener(event -> calculate());
        nadaiChoice.addActionListener(event -> calculate());
        targetAvartanams.addChangeListener(event -> calculate());
        repeatCount.addChangeListener(event -> calculate());
        gapMatras.addChangeListener(event -> calculate());
        offsetValue.addChangeListener(event -> calculate());
        offsetUnit.addActionListener(event -> calculate());
        phraseInput.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent event) { calculate(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent event) { calculate(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent event) { calculate(); }
        });
        updateModeControls();
        return panel;
    }

    private JPanel createSavedTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        savedList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        savedList.setCellRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                SavedKorvai saved = (SavedKorvai) value;
                String nadaiName = manager.nadais().stream()
                        .filter(nadai -> nadai.id().equals(saved.nadai().id()))
                        .map(KorvaiNadai::displayName).findFirst().orElse(saved.nadai().displayName());
                label.setText(saved.name() + " · " + manager.findTala(saved.talaId()).name()
                        + " · " + nadaiName);
                return label;
            }
        });
        savedList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && savedList.getSelectedValue() != null) {
                loadSaved(savedList.getSelectedValue());
            }
        });
        panel.add(new JScrollPane(savedList), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton load = new JButton("Load selected");
        load.addActionListener(event -> {
            if (savedList.getSelectedValue() != null) loadSaved(savedList.getSelectedValue());
        });
        JButton remove = new JButton("Remove selected");
        remove.addActionListener(event -> removeSelectedSaved());
        actions.add(load);
        actions.add(remove);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel createTheoryTab() {
        JPanel panel = new JPanel(new GridLayout(1, 2, 8, 8));
        JPanel talaEditor = new JPanel(new BorderLayout(5, 5));
        talaEditor.setBorder(BorderFactory.createTitledBorder("Editable thalam presets"));
        talaList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        talaList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && talaList.getSelectedValue() != null) {
                TalaDefinition tala = talaList.getSelectedValue();
                theoryName.setText(tala.name());
                angaSpec.setText(formatAngas(tala));
            }
        });
        talaEditor.add(new JScrollPane(talaList), BorderLayout.CENTER);
        JPanel talaForm = new JPanel(new GridLayout(0, 1, 4, 4));
        talaForm.add(new JLabel("Name"));
        talaForm.add(theoryName);
        talaForm.add(new JLabel("<html>Angas: TYPE:aksharas (e.g. LAGHU:4,DRUTAM:2). "
                + "Chapu entries show customary groupings, not canonical Suladi angas.</html>"));
        talaForm.add(angaSpec);
        JPanel talaButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton update = new JButton("Update selected");
        update.addActionListener(event -> updateSelectedTala());
        JButton add = new JButton("Add custom thalam");
        add.addActionListener(event -> addCustomTala());
        JButton remove = new JButton("Remove selected");
        remove.addActionListener(event -> removeSelectedTala());
        talaButtons.add(update);
        talaButtons.add(add);
        talaButtons.add(remove);
        talaForm.add(talaButtons);
        talaEditor.add(talaForm, BorderLayout.SOUTH);

        JPanel lexiconEditor = new JPanel(new BorderLayout(5, 5));
        lexiconEditor.setBorder(BorderFactory.createTitledBorder("Editable solkattu lexicon"));
        lexiconList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lexiconEditor.add(new JScrollPane(lexiconList), BorderLayout.CENTER);
        JPanel lexiconButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton addSyllable = new JButton("Add / edit syllable");
        addSyllable.addActionListener(event -> addOrEditSyllable());
        JButton removeSyllable = new JButton("Remove syllable");
        removeSyllable.addActionListener(event -> removeSyllable());
        lexiconButtons.add(addSyllable);
        lexiconButtons.add(removeSyllable);
        lexiconEditor.add(lexiconButtons, BorderLayout.SOUTH);
        JPanel nadaiEditor = createNadaiEditor();
        JTabbedPane editableLists = new JTabbedPane();
        editableLists.addTab("Nadais", nadaiEditor);
        editableLists.addTab("Solkattu lexicon", lexiconEditor);
        panel.add(talaEditor);
        panel.add(editableLists);
        return panel;
    }

    private JPanel createNadaiEditor() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(BorderFactory.createTitledBorder("Editable nadai definitions"));
        nadaiList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        nadaiList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && nadaiList.getSelectedValue() != null) {
                KorvaiNadai selected = nadaiList.getSelectedValue();
                nadaiName.setText(selected.displayName());
                nadaiMatras.setValue(selected.matrasPerAkshara());
            }
        });
        panel.add(new JScrollPane(nadaiList), BorderLayout.CENTER);
        JPanel editor = new JPanel(new GridLayout(0, 1, 4, 4));
        editor.add(new JLabel("Nadai name"));
        editor.add(nadaiName);
        editor.add(new JLabel("Matras per akshara (1-64)"));
        editor.add(nadaiMatras);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton update = new JButton("Update selected");
        update.addActionListener(event -> updateSelectedNadai());
        JButton add = new JButton("Add custom nadai");
        add.addActionListener(event -> addCustomNadai());
        JButton remove = new JButton("Remove selected");
        remove.addActionListener(event -> removeSelectedNadai());
        buttons.add(update);
        buttons.add(add);
        buttons.add(remove);
        editor.add(buttons);
        panel.add(editor, BorderLayout.SOUTH);
        return panel;
    }

    private void updateModeControls() {
        KorvaiStructureMode mode = (KorvaiStructureMode) modeChoice.getSelectedItem();
        boolean repeated = mode == KorvaiStructureMode.REPEATED_PATTERN;
        boolean gaps = repeated || mode == KorvaiStructureMode.FULL_KORVAI;
        repeatCount.setEnabled(repeated);
        gapMatras.setEnabled(gaps);
        calculate();
    }

    // Rebuild the result summary and grid from current controls; surface validation as UI feedback.
    private void calculate() {
        if (refreshing) return;
        try {
            KorvaiCheckRequest request = readRequest();
            KorvaiCheckResult result = KorvaiChecker.check(request);
            showResult(result);
        } catch (IllegalArgumentException | ArithmeticException e) {
            resultTitle.setText("CHECK INPUT");
            resultSummary.setText(e.getMessage());
            resultDetail.setText(" ");
            resultSpans.setText(" ");
            resultSuggestion.setText(" ");
            gridPanel.removeAll();
            gridPanel.revalidate();
            gridPanel.repaint();
        }
    }

    // Ask for counts only for distinct unknown syllables, then save them into the shared lexicon.
    private void checkWithUnknownPrompts() {
        List<KorvaiParseResult> parses = parseInput();
        List<UnknownSyllable> unknowns = parses.stream()
                .flatMap(parsed -> parsed.unknownSyllables().stream())
                .collect(java.util.stream.Collectors.toMap(UnknownSyllable::text, value -> value,
                        (first, ignored) -> first, java.util.LinkedHashMap::new))
                .values().stream().toList();
        for (UnknownSyllable unknown : unknowns) {
            String response = JOptionPane.showInputDialog(this,
                    "Unknown syllable \"" + unknown.text() + "\" at character "
                            + (unknown.inputPosition() + 1) + ". Assign its matra count:",
                    "Assign Matra Count", JOptionPane.QUESTION_MESSAGE);
            if (response == null) return;
            try {
                int matras = Integer.parseInt(response.trim());
                manager.lexicon().add(unknown.text(), matras);
            } catch (IllegalArgumentException e) {
                showError(e.getMessage() == null ? "Enter a positive whole number." : e.getMessage());
                return;
            }
        }
        persist();
        calculate();
    }

    // Convert UI units and mode-specific phrase text into a validated domain request.
    private KorvaiCheckRequest readRequest() {
        List<KorvaiParseResult> parsed = parseInput();
        for (KorvaiParseResult part : parsed) {
            if (!part.valid()) throw new IllegalArgumentException(part.error());
        }
        TalaDefinition tala = (TalaDefinition) talaChoice.getSelectedItem();
        KorvaiNadai nadai = (KorvaiNadai) nadaiChoice.getSelectedItem();
        KorvaiStructureMode mode = (KorvaiStructureMode) modeChoice.getSelectedItem();
        if (tala == null || nadai == null || mode == null) {
            throw new IllegalArgumentException("Select a thalam, nadai, and structure.");
        }
        int offsetMultiplier = "Aksharas".equals(offsetUnit.getSelectedItem())
                ? nadai.matrasPerAkshara() : 1;
        int offset = Math.multiplyExact((Integer) offsetValue.getValue(), offsetMultiplier);
        return new KorvaiCheckRequest(tala, nadai, mode, parsed,
                (Integer) repeatCount.getValue(), (Integer) gapMatras.getValue(), offset,
                (Integer) targetAvartanams.getValue());
    }

    private List<KorvaiParseResult> parseInput() {
        KorvaiStructureMode mode = (KorvaiStructureMode) modeChoice.getSelectedItem();
        if (mode == KorvaiStructureMode.EXPLICIT_MATRAS) {
            return List.of(KorvaiParser.parseExplicitMatraGroups(phraseInput.getText()));
        }
        if (mode == KorvaiStructureMode.FULL_KORVAI) {
            String[] lines = phraseInput.getText().split("\\R");
            List<KorvaiParseResult> segments = new ArrayList<>();
            for (String line : lines) if (!line.isBlank()) segments.add(KorvaiParser.parse(line, manager.lexicon()));
            if (segments.isEmpty()) segments.add(KorvaiParser.parse("", manager.lexicon()));
            return segments;
        }
        return List.of(KorvaiParser.parse(phraseInput.getText(), manager.lexicon()));
    }

    // Present the model result in summary text, phrase spans, suggestions, and the tala grid.
    private void showResult(KorvaiCheckResult result) {
        resultTitle.setText(result.pass() ? "PASS · Lands on sama" : "NOT YET · Adjust the phrase");
        resultSummary.setText(result.summary());
        resultDetail.setText("Total: " + result.totalMatras() + " matras · "
                + result.fullAvartanams() + " complete avartanam(s) + " + result.leftoverMatras()
                + " matra(s) · landing position: " + position(result.landingMatra(),
                        result.avartanamMatras(), result.matrasPerAkshara()));
        resultSpans.setText(formatSpans(result));
        resultSuggestion.setText(result.suggestion());
        gridPanel.showResult(result, (TalaDefinition) talaChoice.getSelectedItem(),
                (KorvaiNadai) nadaiChoice.getSelectedItem());
    }

    private String position(int matra, int cycle, int perAkshara) {
        if (matra == 0) return "sama";
        return "akshara " + (matra / perAkshara + 1) + ", matra " + (matra % perAkshara + 1)
                + " of " + cycle;
    }

    private String formatSpans(KorvaiCheckResult result) {
        StringBuilder text = new StringBuilder();
        for (KorvaiSpan span : result.spans()) {
            if (!text.isEmpty()) text.append('\n');
            text.append(span.label()).append(": ")
                    .append(positionInCycle(span.startMatra(), result))
                    .append(" → ends at ").append(positionInCycle(span.endMatra(), result));
        }
        return text.toString();
    }

    private String positionInCycle(int absoluteMatra, KorvaiCheckResult result) {
        int cycle = result.avartanamMatras();
        int position = Math.floorMod(absoluteMatra, cycle);
        int cycleNumber = Math.floorDiv(absoluteMatra, cycle) + 1;
        if (position == 0) return "Avartanam " + cycleNumber + ", sama";
        return "Avartanam " + cycleNumber + ", akshara "
                + (position / result.matrasPerAkshara() + 1) + ", matra "
                + (position % result.matrasPerAkshara() + 1);
    }

    private void saveCurrent() {
        try {
            KorvaiCheckRequest request = readRequest();
            if (request.segments().stream().anyMatch(segment -> !segment.unknownSyllables().isEmpty())) {
                showError("Assign matra counts to unknown syllables before saving.");
                return;
            }
            String name = saveName.getText().trim();
            if (name.isEmpty()) {
                name = JOptionPane.showInputDialog(this, "Name this korvai:", "Save Korvai",
                        JOptionPane.QUESTION_MESSAGE);
                if (name == null || name.isBlank()) return;
                saveName.setText(name);
            }
            manager.saveKorvai(new SavedKorvai(name,
                    request.tala().id(), request.nadai(), request.mode(), phraseInput.getText(),
                    request.repeatCount(), request.gapMatras(), request.startingOffsetMatras(),
                    request.targetAvartanams(), notesInput.getText()));
            if (!persist()) return;
            refreshSavedList();
            JOptionPane.showMessageDialog(this, "Korvai saved.", "Saved", JOptionPane.INFORMATION_MESSAGE);
        } catch (IllegalArgumentException | ArithmeticException e) {
            showError(e.getMessage());
        }
    }

    // Restore every saved input before switching back to the Check Korvai tab.
    private void loadSaved(SavedKorvai saved) {
        refreshing = true;
        boolean loaded = false;
        try {
            selectTala(saved.talaId());
            selectNadai(saved.nadai().id());
            modeChoice.setSelectedItem(saved.mode());
            phraseInput.setText(saved.phraseText());
            offsetUnit.setSelectedItem("Matras");
            offsetValue.setValue(saved.startingOffsetMatras());
            repeatCount.setValue(Math.max(1, saved.repeatCount()));
            gapMatras.setValue(Math.max(0, saved.gapMatras()));
            targetAvartanams.setValue(Math.max(0, saved.targetAvartanams()));
            saveName.setText(saved.name());
            notesInput.setText(saved.notes());
            loaded = true;
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        } finally {
            refreshing = false;
        }
        calculate();
        if (loaded) {
            tabs.setSelectedIndex(0);
        }
    }

    private void removeSelectedSaved() {
        SavedKorvai selected = savedList.getSelectedValue();
        if (selected == null) return;
        if (JOptionPane.showConfirmDialog(this, "Remove \"" + selected.name() + "\"?",
                "Remove Korvai", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        manager.removeKorvai(selected.id());
        persist();
        refreshSavedList();
    }

    private void updateSelectedTala() {
        TalaDefinition selected = talaList.getSelectedValue();
        if (selected == null) {
            showError("Select a thalam to update.");
            return;
        }
        try {
            manager.updateTala(selected.id(), theoryName.getText(), parseAngas(angaSpec.getText()));
            refreshTheoryLists(selected);
            refreshTalaChoices(selected.id());
            persist();
            calculate();
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        }
    }

    private void addCustomTala() {
        try {
            String name = "Custom thalam";
            int suffix = 2;
            while (hasTalaName(name)) {
                name = "Custom thalam " + suffix++;
            }
            TalaDefinition tala = new TalaDefinition(name,
                    List.of(new TalaAnga(TalaAngaType.CUSTOM, 4)));
            manager.addTala(tala);
            refreshTheoryLists(tala);
            refreshTalaChoices(tala.id());
            persist();
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        }
    }

    private void removeSelectedTala() {
        TalaDefinition selected = talaList.getSelectedValue();
        if (selected == null) {
            showError("Select a thalam to remove.");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Remove " + selected.name() + "?",
                "Remove Thalam", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            manager.removeTala(selected.id());
            refreshTheoryLists(null);
            talaChoice.setSelectedItem(null);
            refreshTalaChoices((String) null);
            persist();
            calculate();
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        }
    }

    private void addOrEditSyllable() {
        String oldEntry = lexiconList.getSelectedValue();
        String initialText = oldEntry == null ? "" : oldEntry.substring(0, oldEntry.lastIndexOf(" · "));
        String word = JOptionPane.showInputDialog(this, "Syllable or phrase:", initialText);
        if (word == null || word.isBlank()) return;
        String initialMatras = oldEntry == null ? "1"
                : oldEntry.substring(oldEntry.lastIndexOf(" · ") + 3).replace(" matra(s)", "");
        String matraText = JOptionPane.showInputDialog(this, "Matra count:", initialMatras);
        if (matraText == null) return;
        try {
            manager.lexicon().add(word, Integer.parseInt(matraText.trim()));
            refreshLexicon();
            persist();
            calculate();
        } catch (IllegalArgumentException e) {
            showError(e.getMessage() == null ? "Enter a positive whole number." : e.getMessage());
        }
    }

    private void removeSyllable() {
        String selected = lexiconList.getSelectedValue();
        if (selected == null) return;
        String word = selected.substring(0, selected.lastIndexOf(" · "));
        if (JOptionPane.showConfirmDialog(this, "Remove \"" + word + "\" from the lexicon?",
                "Remove Syllable", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        manager.lexicon().remove(word);
        refreshLexicon();
        persist();
        calculate();
    }

    // Translate the theory editor's anga notation into validated tala sections.
    private List<TalaAnga> parseAngas(String value) {
        List<TalaAnga> result = new ArrayList<>();
        for (String item : value.split(",", -1)) {
            String[] parts = item.trim().split(":", 3);
            if (parts.length < 2 || parts.length > 3 || parts[0].isBlank())
                throw new IllegalArgumentException("Use TYPE:aksharas[:label], for example LAGHU:4,DRUTAM:2.");
            try {
                TalaAngaType type = TalaAngaType.valueOf(parts[0].trim().toUpperCase(java.util.Locale.ROOT));
                String label = parts.length == 3 ? parts[2].trim() : "";
                result.add(new TalaAnga(type, Integer.parseInt(parts[1].trim()), label));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Use a valid anga type and positive akshara count: "
                        + "LAGHU, DRUTAM, ANUDRUTAM, CHAPU_GROUPING, or CUSTOM.");
            }
        }
        if (result.isEmpty()) throw new IllegalArgumentException("A thalam needs at least one anga.");
        return result;
    }

    private String formatAngas(TalaDefinition tala) {
        return tala.angas().stream().map(anga -> anga.type().name() + ":" + anga.aksharaCount()
                        + (anga.label().isBlank() ? "" : ":" + anga.label()))
                .reduce((first, second) -> first + "," + second).orElse("");
    }

    private boolean hasTalaName(String name) {
        return manager.thalams().stream()
                .anyMatch(existing -> existing.name().equalsIgnoreCase(name));
    }

    private void refreshTalaChoices() { refreshTalaChoices((String) null); }

    private void refreshTalaChoices(String selectedId) {
        if (selectedId == null && talaChoice.getSelectedItem() instanceof TalaDefinition selected) {
            selectedId = selected.id();
        }
        String idToSelect = selectedId;
        talaChoice.removeAllItems();
        manager.thalams().forEach(talaChoice::addItem);
        if (idToSelect != null) selectTala(idToSelect);
        if (talaChoice.getSelectedItem() == null && talaChoice.getItemCount() > 0) talaChoice.setSelectedIndex(0);
    }

    private void selectTala(String id) {
        for (int i = 0; i < talaChoice.getItemCount(); i++) {
            if (talaChoice.getItemAt(i).id().equals(id)) {
                talaChoice.setSelectedIndex(i);
                return;
            }
        }
        throw new IllegalArgumentException("The saved korvai's thalam is no longer available.");
    }

    private void refreshTheoryLists(TalaDefinition selected) {
        talaModel.clear();
        manager.thalams().forEach(talaModel::addElement);
        if (selected != null) talaList.setSelectedValue(selected, true);
        refreshNadaiList();
    }

    private void refreshNadaiList() {
        nadaiModel.clear();
        manager.nadais().forEach(nadaiModel::addElement);
    }

    private void refreshNadaiChoices(String selectedId) {
        if (selectedId == null && nadaiChoice.getSelectedItem() instanceof KorvaiNadai selected) {
            selectedId = selected.id();
        }
        String idToSelect = selectedId;
        nadaiChoice.removeAllItems();
        manager.nadais().forEach(nadaiChoice::addItem);
        if (idToSelect != null) selectNadai(idToSelect);
        if (nadaiChoice.getSelectedItem() == null && nadaiChoice.getItemCount() > 0) {
            nadaiChoice.setSelectedIndex(0);
        }
    }

    private void selectNadai(String id) {
        for (int i = 0; i < nadaiChoice.getItemCount(); i++) {
            if (nadaiChoice.getItemAt(i).id().equals(id)) {
                nadaiChoice.setSelectedIndex(i);
                return;
            }
        }
        throw new IllegalArgumentException("The saved korvai's nadai is no longer available.");
    }

    private void refreshSavedList() {
        savedModel.clear();
        manager.savedKorvais().forEach(savedModel::addElement);
    }

    private void refreshLexicon() {
        lexiconModel.clear();
        manager.lexicon().entries().entrySet().stream()
                .sorted(Comparator.comparing(Map.Entry::getKey))
                .forEach(entry -> lexiconModel.addElement(
                        entry.getKey() + " · " + entry.getValue() + " matra(s)"));
    }

    private void applyTheme() {
        getContentPane().setBackground(DEEP_BURGUNDY);
        applyThemeToComponent(getContentPane());
    }

    private void applyThemeToComponent(java.awt.Component component) {
        if (component instanceof JPanel panel) {
            panel.setOpaque(true);
            panel.setBackground(panel == getContentPane() ? DEEP_BURGUNDY : BURGUNDY);
            if (panel.getBorder() instanceof javax.swing.border.TitledBorder border) {
                border.setTitleColor(GOLD);
            }
        } else if (component instanceof JTabbedPane tabs) {
            tabs.setBackground(BURGUNDY);
            tabs.setForeground(GOLD);
            tabs.setOpaque(true);
        } else if (component instanceof JLabel label) {
            label.setForeground(CREAM);
        } else if (component instanceof JButton button) {
            button.setBackground(LIGHT_BURGUNDY);
            button.setForeground(GOLD);
            button.setOpaque(true);
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(GOLD, 1),
                    BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        } else if (component instanceof JTextField field) {
            field.setBackground(CREAM);
            field.setForeground(DEEP_BURGUNDY);
            field.setCaretColor(DEEP_BURGUNDY);
        } else if (component instanceof JTextArea area) {
            area.setBackground(CREAM);
            area.setForeground(DEEP_BURGUNDY);
            area.setCaretColor(DEEP_BURGUNDY);
        } else if (component instanceof JComboBox<?> comboBox) {
            comboBox.setBackground(CREAM);
            comboBox.setForeground(DEEP_BURGUNDY);
        } else if (component instanceof JSpinner spinner) {
            spinner.setBackground(CREAM);
            spinner.setForeground(DEEP_BURGUNDY);
        } else if (component instanceof JList<?> list) {
            list.setBackground(BURGUNDY);
            list.setForeground(CREAM);
            list.setSelectionBackground(GOLD);
            list.setSelectionForeground(DEEP_BURGUNDY);
        } else if (component instanceof JScrollPane scrollPane) {
            scrollPane.setBorder(BorderFactory.createLineBorder(GOLD, 1));
            scrollPane.getViewport().setBackground(BURGUNDY);
        }

        if (component instanceof java.awt.Container container) {
            for (java.awt.Component child : container.getComponents()) {
                applyThemeToComponent(child);
            }
        }
    }

    // Keep edits durable in the manager's dedicated data file.
    private boolean persist() {
        try {
            KorvaiStore.save(DATA_FILE, manager);
            return true;
        } catch (IOException e) {
            showError("Could not save Korvai data: " + e.getMessage());
            return false;
        }
    }

    private void addField(JPanel panel, String label, java.awt.Component field) {
        panel.add(new JLabel(label));
        panel.add(field);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Korvai Checker", JOptionPane.ERROR_MESSAGE);
    }
}
