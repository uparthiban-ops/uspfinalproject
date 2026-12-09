package edu.guilford;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Loads, edits, and persists the user's editable adavu reference library. */
final class AdavuLibrary {
    private final Path dataFile;
    private final List<Adavu> entries;

    AdavuLibrary(Path dataFile) throws IOException {
        this.dataFile = dataFile;
        entries = Files.exists(dataFile) ? readEntries() : defaultEntries();
    }

    List<Adavu> entries() {
        return List.copyOf(entries);
    }

    void add(Adavu adavu) throws IOException {
        if (entries.stream().anyMatch(existing -> existing.setName().equalsIgnoreCase(adavu.setName())
                && existing.name().equalsIgnoreCase(adavu.name()))) {
            throw new IllegalArgumentException("An adavu with that name already exists in this part.");
        }
        List<Adavu> updated = new ArrayList<>(entries);
        updated.add(adavu);
        writeEntries(updated);
        entries.clear();
        entries.addAll(updated);
    }

    void remove(Adavu adavu) throws IOException {
        List<Adavu> updated = new ArrayList<>(entries);
        if (!updated.remove(adavu)) {
            throw new IllegalStateException("The selected adavu is no longer in the library.");
        }
        writeEntries(updated);
        entries.clear();
        entries.addAll(updated);
    }

    private List<Adavu> readEntries() throws IOException {
        // Decode one versioned, delimiter-separated record per line and reject corrupt data early.
        List<Adavu> loaded = new ArrayList<>();
        List<String> lines = Files.readAllLines(dataFile, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String[] fields = lines.get(i).split("\\|", -1);
            try {
                if (fields.length != 5 || !fields[0].equals("A")) {
                    throw new IllegalArgumentException("Unrecognized library entry");
                }
                Adavu entry = new Adavu(decode(fields[1]), decode(fields[2]),
                        decode(fields[3]), decode(fields[4]));
                if (loaded.stream().anyMatch(existing ->
                        existing.setName().equalsIgnoreCase(entry.setName())
                                && existing.name().equalsIgnoreCase(entry.name()))) {
                    throw new IllegalArgumentException("Duplicate adavu name in a part");
                }
                loaded.add(entry);
            } catch (IllegalArgumentException e) {
                throw new IOException("Invalid Adavu Library data on line " + (i + 1)
                        + ": " + e.getMessage(), e);
            }
        }
        return loaded;
    }

    private void writeEntries(List<Adavu> values) throws IOException {
        // Base64 keeps user text (including separators and line breaks) safe in the flat-file format.
        List<String> lines = values.stream().map(entry -> String.join("|", "A",
                encode(entry.name()), encode(entry.setName()),
                encode(entry.jathi()), encode(entry.notes()))).toList();
        Files.write(dataFile, lines, StandardCharsets.UTF_8);
    }

    private static String encode(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String value) {
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }

    private static List<Adavu> defaultEntries() {
        List<Adavu> adavus = new ArrayList<>();
        adavus.add(new Adavu("Tatta Adavu 1", "Tatta",
                "Tai ya tai hi",
                "Flat tap with the right foot (tai ya), then the left (tai hi). One tap on each side counts as one step.\n\nLift the foot toward the inner thigh before each tap, strike with the whole sole, keep palms at the waist facing outward, and hold araimandi."));
        adavus.add(new Adavu("Tatta Adavu 2", "Tatta",
                "Tai ya tai hi Tai ya tai hi",
                "Two flat taps with the right foot, then two with the left. Four taps in total count as one side.\n\nUse the same flat-foot rules as Tatta 1."));
        adavus.add(new Adavu("Tatta Adavu 3", "Tatta",
                "Tai Tai Tam",
                "Three flat taps with the right foot (Tai Tai Tam), then three flat taps with the left (Tai Tai Tam)."));
        adavus.add(new Adavu("Tatta Adavu 4", "Tatta",
                "Tai Tai Tai Ya Tam",
                "Stamp the feet alternately four times."));
        adavus.add(new Adavu("Tatta Adavu 5", "Tatta",
                "Tai ya Tai ya Tai Tai Tam",
                "The first two taps are slow, with two syllables per tap; the final Tai, Tai, Tam are quick, with one syllable per tap.\n\nKeep the quick taps as flat and clear as the slow ones."));
        adavus.add(new Adavu("Tatta Adavu 6", "Tatta",
                "Tai Tai Tam Tai Tai Tam",
                "Stamp the feet three times, pause slightly, then stamp three times again."));
        adavus.add(new Adavu("Tatta Adavu 7", "Tatta",
                "Tai Tai Tat Tat Tai Tai Tam",
                "Stamp twice, then the other foot once, then the original feet three more times for seven beats."));
        adavus.add(new Adavu("Natta Adavu 1", "Natta",
                "Tai yum tat tat, tai yum tam",
                "Stretch the leg to the side, strike the heel, and return to araimandi.\n\nThe standing leg holds araimandi and the torso does not lean."));
        adavus.add(new Adavu("Natta Adavu 2", "Natta",
                "Tai yum tat tat, tai yum tam, Tai yum tat tat, tai yum tam",
                "Repeat the Natta Adavu 1 phrase twice consecutively on each side."));
        adavus.add(new Adavu("Natta Adavu 3", "Natta",
                "Tai yum tat tat, tai yum tam, Tai yum tat tat, tai yum tam",
                "Stretch one leg to the side and strike the heel, then repeat with the other leg. Finish with a back tap such as dit dit thai."));
        adavus.add(new Adavu("Natta Adavu 4", "Natta",
                "Tai yum tat tat, tai yum tam, Tai yum tat tat, tai yum tam, Tai yum tat tat, tai yum tam, Tai yum tat tat, tai yum tam",
                "Double each movement from Natta Adavu 3. Hold the standing leg in araimandi throughout."));
        adavus.add(new Adavu("Visharu Adavu 1", "Visharu",
                "Ta tai tai ta (Tai ha tai hi)",
                "Cross the feet into the swastika position and sweep side to side.\n\nKeep the torso centered while the feet travel. Keep soft and loud sounds distinct."));
        adavus.add(new Adavu("Tatti Mettu Adavu", "Tatti Mettu",
                "Tat tai ta ha, dhit tai ta ha",
                "Combine a flat tap with a heel strike. Count both halves evenly and keep heel contact clean and crisp."));
        adavus.add(new Adavu("Kuditta Mettu Adavu", "Kuditta Mettu",
                "Tai hat tai hi",
                "Jump onto the toes, then strike the heels down while the toes remain in contact with the floor.\n\nKeep araimandi on every landing and make jumps small and controlled."));
        adavus.add(new Adavu("Tat Tai Ta Ha Adavu", "Tat Tai Ta Ha",
                "Tai tai taa haa",
                "A bridge between tapping and jumping adavus. Keep the four syllables even, with the final two held longer."));
        adavus.add(new Adavu("Sarikkal Adavu", "Sarikkal",
                "Tai kat tai hi",
                "Slide or glide smoothly without hopping or bouncing. Transfer weight within araimandi and keep both knees turned out."));
        adavus.add(new Adavu("Mandi Adavu", "Mandi",
                "Tat tai taa",
                "Rise and sit smoothly in the full-sitting (muzhumandi) position. Keep the spine straight and do not sit back on the heels."));
        adavus.add(new Adavu("Small Teermanam", "Teermanam",
                "Tari kita tom",
                "A concluding adavu repeated three times. The final landing of the third repeat must fall exactly on sam."));
        adavus.add(new Adavu("Big Teermanam", "Teermanam",
                "Tari kita tom",
                "A big teermanam joins several units. Work out the count first and finish the three repeats exactly on sam."));
        return adavus;
    }
}
