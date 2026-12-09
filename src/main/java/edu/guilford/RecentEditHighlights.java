package edu.guilford;

import java.awt.Color;
import java.util.IdentityHashMap;
import java.util.Map;
import javax.swing.Timer;

/** Tracks recently saved edits by object identity and refreshes their Swing views after ten seconds. */
final class RecentEditHighlights {
    static final Color HIGHLIGHT_COLOR = new Color(246, 224, 166);
    private static final long HIGHLIGHT_DURATION_NANOS = 10_000_000_000L;
    private static final Map<Object, Long> HIGHLIGHTED_UNTIL = new IdentityHashMap<>();

    private RecentEditHighlights() { }

    static void mark(Object item, Runnable refreshAfterExpiry) {
        // Store a monotonic expiry so system clock changes do not affect the highlight duration.
        long expiry = System.nanoTime() + HIGHLIGHT_DURATION_NANOS;
        synchronized (HIGHLIGHTED_UNTIL) {
            removeExpired(System.nanoTime());
            HIGHLIGHTED_UNTIL.put(item, expiry);
        }
        Timer timer = new Timer(10_000, event -> {
            isHighlighted(item);
            refreshAfterExpiry.run();
        });
        timer.setRepeats(false);
        timer.start();
    }

    static boolean isHighlighted(Object item) {
        synchronized (HIGHLIGHTED_UNTIL) {
            long now = System.nanoTime();
            removeExpired(now);
            Long expiry = HIGHLIGHTED_UNTIL.get(item);
            return expiry != null && expiry > now;
        }
    }

    private static void removeExpired(long now) {
        HIGHLIGHTED_UNTIL.entrySet().removeIf(entry -> entry.getValue() <= now);
    }
}
