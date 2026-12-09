package edu.guilford;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Owns editable tala/nadai definitions, syllable counts, and saved korvai records. */
public final class KorvaiManager implements Serializable {
    private static final long serialVersionUID = 1L;
    private final List<TalaDefinition> thalams = new ArrayList<>();
    private final List<KorvaiNadai> nadais = new ArrayList<>(List.of(KorvaiNadai.values()));
    private final SyllableLexicon lexicon = SyllableLexicon.defaults();
    private final List<SavedKorvai> savedKorvais = new ArrayList<>();

    public KorvaiManager() {
        thalams.addAll(defaultThalams());
    }

    private void ensureTalaNameAvailable(String name, String exceptId) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Tala name cannot be blank.");
        if (thalams.stream().anyMatch(tala -> !tala.id().equals(exceptId)
                && tala.name().equalsIgnoreCase(name.trim()))) {
            throw new IllegalArgumentException("A thalam with that name already exists.");
        }
    }

    public List<TalaDefinition> thalams() { return List.copyOf(thalams); }
    public List<KorvaiNadai> nadais() { return List.copyOf(nadais); }
    public SyllableLexicon lexicon() { return lexicon; }
    public List<SavedKorvai> savedKorvais() {
        return savedKorvais.stream()
                .sorted(java.util.Comparator.comparing(SavedKorvai::savedAt).reversed()).toList();
    }

    public TalaDefinition findTala(String id) {
        return thalams.stream().filter(tala -> tala.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Select an available thalam."));
    }

    public void addTala(TalaDefinition tala) {
        Objects.requireNonNull(tala);
        ensureTalaNameAvailable(tala.name(), null);
        thalams.add(tala);
    }

    public void updateTala(String id, String name, List<TalaAnga> angas) {
        TalaDefinition tala = findTala(id);
        if (angas == null || angas.isEmpty()) throw new IllegalArgumentException("A tala needs at least one anga.");
        List<TalaAnga> updatedAngas = List.copyOf(angas);
        ensureTalaNameAvailable(name, id);
        tala.setName(name);
        tala.setAngas(updatedAngas);
    }

    public void addNadai(KorvaiNadai nadai) {
        Objects.requireNonNull(nadai);
        if (nadais.stream().anyMatch(existing ->
                existing.displayName().equalsIgnoreCase(nadai.displayName()))) {
            throw new IllegalArgumentException("A nadai with that name already exists.");
        }
        nadais.add(nadai);
    }

    public void updateNadai(String id, String name, int matrasPerAkshara) {
        int index = indexOfNadai(id);
        KorvaiNadai updated = KorvaiNadai.withId(id, name, matrasPerAkshara);
        if (nadais.stream().anyMatch(existing -> !existing.id().equals(id)
                && existing.displayName().equalsIgnoreCase(updated.displayName()))) {
            throw new IllegalArgumentException("A nadai with that name already exists.");
        }
        nadais.set(index, updated);
    }

    public void removeNadai(String id) {
        if (savedKorvais.stream().anyMatch(saved -> saved.nadai().id().equals(id))) {
            throw new IllegalArgumentException("This nadai is used by a saved korvai; keep it or update those korvais first.");
        }
        if (nadais.size() == 1) {
            throw new IllegalArgumentException("Keep at least one nadai in the checker.");
        }
        if (nadais.removeIf(nadai -> nadai.id().equals(id))) return;
        throw new IllegalArgumentException("Nadai was not found.");
    }

    public void removeTala(String id) {
        if (savedKorvais.stream().anyMatch(saved -> saved.talaId().equals(id))) {
            throw new IllegalArgumentException("This thalam is used by a saved korvai; keep it or update those korvais first.");
        }
        if (thalams.size() == 1) {
            throw new IllegalArgumentException("Keep at least one thalam in the checker.");
        }
        if (!thalams.removeIf(tala -> tala.id().equals(id))) {
            throw new IllegalArgumentException("Thalam was not found.");
        }
    }

    public void saveKorvai(SavedKorvai korvai) { savedKorvais.add(Objects.requireNonNull(korvai)); }

    public void removeKorvai(String id) {
        if (!savedKorvais.removeIf(korvai -> korvai.id().equals(id))) {
            throw new IllegalArgumentException("Saved korvai was not found.");
        }
    }

    private int indexOfNadai(String id) {
        for (int index = 0; index < nadais.size(); index++) {
            if (nadais.get(index).id().equals(id)) return index;
        }
        throw new IllegalArgumentException("Nadai was not found.");
    }

    private static List<TalaDefinition> defaultThalams() {
        // Seed common tala patterns so the checker is usable before custom theory is entered.
        return List.of(
                tala("Adi (Chatusra Jati Triputa)", anga(TalaAngaType.LAGHU, 4),
                        anga(TalaAngaType.DRUTAM, 2), anga(TalaAngaType.DRUTAM, 2)),
                tala("Rupakam", anga(TalaAngaType.DRUTAM, 2), anga(TalaAngaType.LAGHU, 4)),
                tala("Khanda Chapu", anga(TalaAngaType.CHAPU_GROUPING, 2),
                        anga(TalaAngaType.CHAPU_GROUPING, 3)),
                tala("Misra Chapu", anga(TalaAngaType.CHAPU_GROUPING, 3),
                        anga(TalaAngaType.CHAPU_GROUPING, 2), anga(TalaAngaType.CHAPU_GROUPING, 2)),
                tala("Misra Triputa (Tisra Jati)", anga(TalaAngaType.LAGHU, 3),
                        anga(TalaAngaType.DRUTAM, 2), anga(TalaAngaType.DRUTAM, 2)),
                tala("Eka (Chatusra Jati)", anga(TalaAngaType.LAGHU, 4)),
                tala("Matya (Chatusra Jati)", anga(TalaAngaType.LAGHU, 4),
                        anga(TalaAngaType.DRUTAM, 2), anga(TalaAngaType.LAGHU, 4)),
                tala("Jhampa (Misra Jati)", anga(TalaAngaType.LAGHU, 7),
                        anga(TalaAngaType.ANUDRUTAM, 1), anga(TalaAngaType.DRUTAM, 2)),
                tala("Ata (Khanda Jati)", anga(TalaAngaType.LAGHU, 5),
                        anga(TalaAngaType.LAGHU, 5), anga(TalaAngaType.DRUTAM, 2),
                        anga(TalaAngaType.DRUTAM, 2)),
                tala("Dhruva (Chatusra Jati)", anga(TalaAngaType.LAGHU, 4),
                        anga(TalaAngaType.DRUTAM, 2), anga(TalaAngaType.LAGHU, 4),
                        anga(TalaAngaType.LAGHU, 4)));
    }

    private static TalaAnga anga(TalaAngaType type, int aksharas) {
        return new TalaAnga(type, aksharas);
    }

    private static TalaDefinition tala(String name, TalaAnga... angas) {
        return new TalaDefinition(name, List.of(angas));
    }
}
