package edu.guilford;

import java.io.IOException;
import java.nio.file.Path;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/** Swing application entry point; loads each saved model before showing the main planner window. */
public class Main {
    public static void main(String[] args) {
        // Swing components are created on the event-dispatch thread for safe UI updates.
        SwingUtilities.invokeLater(() -> {
            try {
                Planner planner = new Planner(Path.of("practice-planner-data.txt"));
                planner.load();
                PerformanceManager performanceManager = PerformanceStore.load(
                        Path.of("performance-planner-data.bin"));
                KorvaiManager korvaiManager = KorvaiStore.load(Path.of("korvai-checker-data.bin"));
                new PracticePlannerFrame(planner, performanceManager, korvaiManager).setVisible(true);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null,
                        "Could not load planner data: " + e.getMessage(),
                        "Planner Data Error", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
