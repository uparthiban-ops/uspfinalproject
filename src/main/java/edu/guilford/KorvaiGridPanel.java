package edu.guilford;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;

/** Renders checker output as an interactive, color-coded matra grid grouped by tala anga. */
final class KorvaiGridPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final Color SAMA = new Color(255, 220, 110);
    private static final Color BURGUNDY = new Color(104, 18, 52);
    private static final Color PASS_END = new Color(120, 220, 145);
    private static final Color FAIL_END = new Color(245, 120, 120);
    private static final Color[] REPEAT_COLORS = {
            new Color(255, 248, 235), new Color(228, 238, 255), new Color(237, 250, 229),
            new Color(255, 235, 222), new Color(244, 230, 250)
    };

    KorvaiGridPanel() {
        super(new BorderLayout());
    }

    void showResult(KorvaiCheckResult result, TalaDefinition tala, KorvaiNadai nadai) {
        // Bound the number of Swing cells so unusually long inputs cannot freeze the interface.
        removeAll();
        int cycle = result.avartanamMatras();
        int firstCycle = Math.floorDiv(result.startingOffsetMatras(), cycle);
        int lastCycle = Math.floorDiv(Math.max(result.startingOffsetMatras(),
                result.startingOffsetMatras() + result.totalMatras() - 1), cycle);
        long rowCount = Math.max(1L, (long) lastCycle - firstCycle + 1);
        long cells = rowCount * cycle;
        if (cells > 120_000 || cycle > 12_000) {
            add(new JLabel("This phrase is too long to draw in full. Shorten it to view the matra grid.",
                    SwingConstants.CENTER), BorderLayout.CENTER);
            revalidate();
            repaint();
            return;
        }
        JPanel cycles = new JPanel();
        cycles.setLayout(new javax.swing.BoxLayout(cycles, javax.swing.BoxLayout.Y_AXIS));
        for (long cycleNumber = firstCycle; cycleNumber <= lastCycle; cycleNumber++) {
            int cycleIndex = (int) cycleNumber;
            int rowStart = (int) (cycleNumber * cycle);
            JPanel cycleRow = new JPanel(new BorderLayout(3, 3));
            cycleRow.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(212, 175, 55), 1),
                    BorderFactory.createEmptyBorder(5, 5, 5, 5)));
            String cycleTitle = cycleIndex < 0 ? "Avartanam " + (cycleIndex + 1) + " (before sama)"
                    : "Avartanam " + (cycleIndex + 1);
            cycleRow.add(new JLabel(cycleTitle + " · sama is highlighted; each akshara has "
                    + nadai.matrasPerAkshara() + " matras"), BorderLayout.NORTH);
            cycleRow.add(buildAngaRow(result, tala, nadai, rowStart), BorderLayout.CENTER);
            cycles.add(cycleRow);
        }
        JScrollPane scroll = new JScrollPane(cycles,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.getAccessibleContext().setAccessibleName("Korvai thalam grid");
        add(scroll, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    private JPanel buildAngaRow(KorvaiCheckResult result, TalaDefinition tala,
                                KorvaiNadai nadai, int rowStart) {
        // Build each tala anga, akshara, and nadai subdivision as nested panels and cells.
        JPanel header = new JPanel();
        header.setLayout(new javax.swing.BoxLayout(header, javax.swing.BoxLayout.X_AXIS));
        int aksharaStart = 0;
        for (TalaAnga anga : tala.angas()) {
            JPanel angaPanel = new JPanel(new BorderLayout(2, 2));
            String label = anga.label().isBlank() ? anga.type().displayName() : anga.label();
            JLabel title = new JLabel(label + " · " + anga.type().gesture(), SwingConstants.CENTER);
            title.setOpaque(true);
            title.setBackground(new Color(238, 205, 112));
            title.setToolTipText(label + ", " + anga.aksharaCount() + " akshara");
            angaPanel.add(title, BorderLayout.NORTH);
            JPanel beats = new JPanel(new GridLayout(1, anga.aksharaCount(), 2, 2));
            beats.setPreferredSize(new Dimension(anga.aksharaCount()
                    * nadai.matrasPerAkshara() * 56, 76));
            for (int beat = 0; beat < anga.aksharaCount(); beat++) {
                int akshara = aksharaStart + beat;
                JPanel subdivisions = new JPanel(new BorderLayout(1, 1));
                String gesture = beat == 0 ? anga.type().gesture() : "finger count";
                subdivisions.add(new JLabel("Beat " + (akshara + 1) + " · " + gesture,
                        SwingConstants.CENTER), BorderLayout.NORTH);
                JPanel cells = new JPanel(new GridLayout(1, nadai.matrasPerAkshara(), 1, 1));
                for (int sub = 0; sub < nadai.matrasPerAkshara(); sub++) {
                    int absoluteMatra = rowStart + akshara * nadai.matrasPerAkshara() + sub;
                    KorvaiToken token = tokenAt(result.tokens(), absoluteMatra);
                    boolean atEnd = absoluteMatra == result.startingOffsetMatras() + result.totalMatras() - 1;
                    JLabel matra = new JLabel(cellText(token, absoluteMatra, nadai,
                            cycleSize(tala, nadai)), SwingConstants.CENTER);
                    matra.setOpaque(true);
                    matra.setPreferredSize(new Dimension(56, 44));
                    matra.setBorder(BorderFactory.createLineBorder(Color.GRAY));
                    Color background = token == null ? Color.WHITE
                            : token.unknown() ? BURGUNDY : colorForSpan(result.spans(), absoluteMatra);
                    if (absoluteMatra == 0) background = SAMA;
                    if (atEnd) background = result.landsOnSama() ? PASS_END : FAIL_END;
                    matra.setBackground(background);
                    matra.setForeground(Color.BLACK);
                    matra.setToolTipText(cellTooltip(absoluteMatra, token, nadai, result, cycleSize(tala, nadai)));
                    cells.add(matra);
                }
                subdivisions.add(cells, BorderLayout.CENTER);
                beats.add(subdivisions);
            }
            angaPanel.add(beats, BorderLayout.CENTER);
            angaPanel.setPreferredSize(new Dimension(anga.aksharaCount()
                    * nadai.matrasPerAkshara() * 56, 104));
            header.add(angaPanel);
            aksharaStart += anga.aksharaCount();
        }
        return header;
    }

    private int cycleSize(TalaDefinition tala, KorvaiNadai nadai) {
        return tala.totalAksharas() * nadai.matrasPerAkshara();
    }

    private KorvaiToken tokenAt(List<KorvaiToken> tokens, int absoluteMatra) {
        // Tokens are ordered by matra start, allowing a binary search for the token covering a cell.
        int low = 0;
        int high = tokens.size() - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            KorvaiToken token = tokens.get(middle);
            if (absoluteMatra < token.matraStart()) {
                high = middle - 1;
            } else if ((long) absoluteMatra >= (long) token.matraStart() + token.matras()) {
                low = middle + 1;
            } else {
                return token;
            }
        }
        return null;
    }

    private String cellText(KorvaiToken token, int absoluteMatra, KorvaiNadai nadai, int cycle) {
        if (Math.floorMod(absoluteMatra, cycle) == 0) {
            return "<html><b>SAMA</b><br>" + tokenLabel(token, absoluteMatra) + "</html>";
        }
        int subdivision = Math.floorMod(absoluteMatra, nadai.matrasPerAkshara());
        String beat = subdivision == 0 ? "<b>" + (Math.floorDiv(absoluteMatra, nadai.matrasPerAkshara()) + 1)
                + "</b>" : "";
        return "<html>" + beat + (beat.isEmpty() ? "" : "<br>") + tokenLabel(token, absoluteMatra) + "</html>";
    }

    private String tokenLabel(KorvaiToken token, int absoluteMatra) {
        if (token == null) return "";
        if (token.matraStart() != absoluteMatra) return "·";
        String label = token.rest() ? "rest" : token.text();
        return escape(label);
    }

    private String cellTooltip(int absoluteMatra, KorvaiToken token, KorvaiNadai nadai,
                               KorvaiCheckResult result, int cycle) {
        int cyclePosition = Math.floorMod(absoluteMatra, cycle);
        int akshara = cyclePosition / nadai.matrasPerAkshara() + 1;
        int subdivision = cyclePosition % nadai.matrasPerAkshara() + 1;
        String text = "Akshara " + akshara + ", matra " + subdivision;
        if (absoluteMatra == 0) text += " · sama";
        if (token != null) text += " · " + (token.rest() ? "rest" : token.text())
                + " (" + token.matras() + " matra(s))";
        if (absoluteMatra == result.startingOffsetMatras() + result.totalMatras() - 1)
            text += " · phrase ends after this matra";
        return text;
    }

    private Color colorForSpan(List<KorvaiSpan> spans, int matra) {
        // Find which phrase/repeat contains this matra and use its corresponding grid color.
        int low = 0;
        int high = spans.size() - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            KorvaiSpan span = spans.get(middle);
            if (matra < span.startMatra()) {
                high = middle - 1;
            } else if (matra >= span.endMatra()) {
                low = middle + 1;
            } else {
                return REPEAT_COLORS[middle % REPEAT_COLORS.length];
            }
        }
        return Color.WHITE;
    }

    private String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
