package edu.guilford;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Verifies that editable adavu library changes persist without replacing built-in entries. */
class AdavuLibraryTest {
    @TempDir
    Path tempDir;

    @Test
    void addedAndDeletedEntriesPersistWithoutRemovingBuiltInEntries() throws IOException {
        Path dataFile = tempDir.resolve("adavu-library-data.txt");
        AdavuLibrary library = new AdavuLibrary(dataFile);
        int builtInCount = library.entries().size();
        Adavu custom = new Adavu("Custom Adavu", "Custom Part", "Tai ta",
                "Practice the movement evenly.");

        library.add(custom);
        AdavuLibrary afterAdd = new AdavuLibrary(dataFile);

        assertEquals(builtInCount + 1, afterAdd.entries().size());
        assertTrue(afterAdd.entries().contains(custom));

        afterAdd.remove(custom);
        AdavuLibrary afterDelete = new AdavuLibrary(dataFile);

        assertEquals(builtInCount, afterDelete.entries().size());
        assertFalse(afterDelete.entries().contains(custom));
        assertTrue(afterDelete.entries().stream().anyMatch(entry -> entry.name().equals("Tatta Adavu 1")));
    }
}
