package edu.guilford;

import java.io.Serializable;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** One editable row in a performance's run-of-show spreadsheet. */
public final class RunOfShowEntry implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final int START_TIME = 0;
    public static final int DURATION_MINUTES = 1;
    public static final int EVENT = 2;
    public static final int DESCRIPTION = 3;
    public static final int PERSON = 4;
    public static final int MICS = 5;
    public static final int PPT_SLIDE = 6;
    public static final int BACKSCREEN_ONLY = 7;
    public static final int CYC = 8;
    public static final int STAGE_LIGHTS = 9;
    public static final int REMARKS = 10;

    public static final List<String> COLUMN_NAMES = List.of(
            "Start Time", "Duration (Min)", "Event", "Description", "Person",
            "Mics", "PPT Slide", "Backscreen Only", "Cyc", "Stage Lights", "Remarks");

    private String[] values;

    public RunOfShowEntry() {
        this(COLUMN_NAMES.size());
    }

    RunOfShowEntry(int columnCount) {
        values = new String[columnCount];
        Arrays.fill(values, "");
    }

    public String valueAt(int column) {
        return values[column];
    }

    public void setValueAt(int column, String value) {
        values[column] = Objects.requireNonNullElse(value, "");
    }

    void ensureColumnCount(int columnCount) {
        if (values.length < columnCount) {
            int previousCount = values.length;
            values = Arrays.copyOf(values, columnCount);
            Arrays.fill(values, previousCount, columnCount, "");
        }
    }

    void addColumn() {
        ensureColumnCount(values.length + 1);
    }

    void removeColumn(int column) {
        // Shift later cells left so their values remain paired with their matching headers.
        String[] updatedValues = new String[values.length - 1];
        System.arraycopy(values, 0, updatedValues, 0, column);
        System.arraycopy(values, column + 1, updatedValues, column,
                values.length - column - 1);
        values = updatedValues;
    }
}
