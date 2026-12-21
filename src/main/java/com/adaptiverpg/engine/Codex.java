package com.adaptiverpg.engine;

import com.adaptiverpg.analytics.DifficultyTier;
import com.adaptiverpg.entities.Enemy;
import com.adaptiverpg.entities.Pet;
import com.adaptiverpg.inventory.Weapon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Bestiari & Kodeks Koleksi: melacak senjata yang ditemukan, pet yang menetas (6/6),
 * bos mitologi yang dikalahkan, serta pencapaian (achievements) yang berhasil dibuka.
 */
public final class Codex {

    public record BossEntry(String id, String name, String title, String biome, String note) {}

    private static final List<BossEntry> BOSS_CATALOG = List.of(
        new BossEntry("medusa", "Medusa / Naga Pasir", "Penguasa Gurun", "Gurun Pasir", "Menguras MP & menghukum spam jurus."),
        new BossEntry("hydra", "Hydra / Naga Es", "Penjaga Negeri Es", "Negeri Es", "Tahan dingin, lemah terhadap elemen API."),
        new BossEntry("minotaur", "Minotaur / Raja Gunung Api", "Penguasa Labirin", "Gunung Api", "Bos akhir agresif, lemah terhadap ES."),
        new BossEntry("chimera", "Chimera / Raja Rimba", "Pemangsa Hutan Racun", "Hutan Racun", "Serangan racun & api mematikan."),
        new BossEntry("cerberus", "Cerberus / Penjaga Gerbang", "Anjing Neraka", "Kuburan Terkutuk", "Tiga taring cepat & penghancur perisai."),
        new BossEntry("cyclops", "Cyclops / Titan Kristal", "Pandai Besi Raksasa", "Gua Kristal", "Hantaman berat dengan pertahanan tinggi.")
    );

    private final Set<String> discoveredWeapons = new LinkedHashSet<>();
    private final EnumSet<Pet> hatchedPets = EnumSet.noneOf(Pet.class);
    private final Map<String, Integer> bossDefeats = new LinkedHashMap<>();
    private final EnumSet<Achievement> unlockedAchievements = EnumSet.noneOf(Achievement.class);

    private int totalKills;
    private int totalParries;
    private int superEffectiveHits;
    private int phaseTwoBossKills;
    private int maxStageReached;

    public Codex() {
        discoveredWeapons.add(Weapon.basicSword().getId());
    }

    public static List<BossEntry> bossCatalog() {
        return BOSS_CATALOG;
    }

    public static List<Weapon> weaponCatalog() {
        return Weapon.allCatalogWeapons();
    }

    public List<Achievement> recordWeapon(Weapon weapon) {
        if (weapon == null) {
            return List.of();
        }
        discoveredWeapons.add(weapon.getId());
        return evaluateAchievements();
    }

    public List<Achievement> recordPetHatched(Pet pet) {
        if (pet == null) {
            return List.of();
        }
        hatchedPets.add(pet);
        return evaluateAchievements();
    }

    public List<Achievement> recordParrySuccess() {
        totalParries++;
        return evaluateAchievements();
    }

    public List<Achievement> recordSuperEffectiveHit() {
        superEffectiveHits++;
        return evaluateAchievements();
    }

    public List<Achievement> recordStageReached(int stageIndex) {
        if (stageIndex > maxStageReached) {
            maxStageReached = stageIndex;
        }
        return evaluateAchievements();
    }

    public List<Achievement> recordEnemyDefeated(Enemy enemy, DifficultyTier tier) {
        if (enemy == null) {
            return List.of();
        }
        totalKills++;
        if (enemy.isBoss()) {
            bossDefeats.merge(enemy.getArchetypeId(), 1, Integer::sum);
            if (enemy.isPhaseTwo()) {
                phaseTwoBossKills++;
            }
        }
        List<Achievement> newlyUnlocked = new ArrayList<>(evaluateAchievements());
        if ((tier == DifficultyTier.DEMONIC || tier == DifficultyTier.APOLLYON)
            && unlockedAchievements.add(Achievement.PENYINTAS_APOLLYON)) {
            newlyUnlocked.add(Achievement.PENYINTAS_APOLLYON);
        }
        return newlyUnlocked;
    }

    private List<Achievement> evaluateAchievements() {
        List<Achievement> newlyUnlocked = new ArrayList<>();
        check(totalKills >= 1, Achievement.DARAH_PERTAMA, newlyUnlocked);
        check(!bossDefeats.isEmpty(), Achievement.PENAKLUK_BOS, newlyUnlocked);
        check(phaseTwoBossKills >= 1, Achievement.PEMECAH_FASE, newlyUnlocked);
        check(totalParries >= 5, Achievement.AHLI_TANGKIS, newlyUnlocked);
        check(superEffectiveHits >= 5, Achievement.PAKAR_ELEMEN, newlyUnlocked);
        check(hatchedPets.size() >= Pet.values().length, Achievement.KOLEKTOR_PET, newlyUnlocked);
        check(discoveredWeapons.size() >= 8, Achievement.KOLEKTOR_SENJATA, newlyUnlocked);
        check(maxStageReached >= 3, Achievement.PENJELAJAH_DALAM, newlyUnlocked);
        check(bossDefeats.containsKey("minotaur") || bossDefeats.size() >= BOSS_CATALOG.size(),
            Achievement.JUARA_LABIRIN, newlyUnlocked);
        return newlyUnlocked;
    }

    private void check(boolean condition, Achievement ach, List<Achievement> out) {
        if (condition && unlockedAchievements.add(ach)) {
            out.add(ach);
        }
    }

    public Set<String> getDiscoveredWeapons() { return Collections.unmodifiableSet(discoveredWeapons); }
    public Set<Pet> getHatchedPets() { return Collections.unmodifiableSet(hatchedPets); }
    public Map<String, Integer> getBossDefeats() { return Collections.unmodifiableMap(bossDefeats); }
    public Set<Achievement> getUnlockedAchievements() { return Collections.unmodifiableSet(unlockedAchievements); }

    public int getBossDefeatCount(String archetypeId) {
        return bossDefeats.getOrDefault(archetypeId, 0);
    }

    public int getTotalKills() { return totalKills; }
    public int getTotalParries() { return totalParries; }
    public int getSuperEffectiveHits() { return superEffectiveHits; }
    public int getPhaseTwoBossKills() { return phaseTwoBossKills; }
    public int getMaxStageReached() { return maxStageReached; }

    public int getOverallCompletionPercent() {
        int total = weaponCatalog().size() + Pet.values().length + BOSS_CATALOG.size() + Achievement.values().length;
        int done = discoveredWeapons.size() + hatchedPets.size() + bossDefeats.size() + unlockedAchievements.size();
        return total == 0 ? 0 : Math.min(100, (int) Math.round(done * 100.0 / total));
    }

    public void exportProperties(Properties props) {
        props.setProperty("codex.weapons", String.join(",", discoveredWeapons));
        props.setProperty("codex.pets", hatchedPets.stream().map(Enum::name)
            .collect(java.util.stream.Collectors.joining(",")));
        props.setProperty("codex.bosses", bossDefeats.entrySet().stream()
            .map(e -> e.getKey() + ":" + e.getValue())
            .collect(java.util.stream.Collectors.joining(",")));
        props.setProperty("codex.achievements", unlockedAchievements.stream().map(Enum::name)
            .collect(java.util.stream.Collectors.joining(",")));
        props.setProperty("codex.kills", String.valueOf(totalKills));
        props.setProperty("codex.parries", String.valueOf(totalParries));
        props.setProperty("codex.superEffective", String.valueOf(superEffectiveHits));
        props.setProperty("codex.phaseTwoBossKills", String.valueOf(phaseTwoBossKills));
        props.setProperty("codex.maxStage", String.valueOf(maxStageReached));
    }

    public void importProperties(Properties props) {
        if (props == null) {
            return;
        }
        discoveredWeapons.clear();
        discoveredWeapons.add(Weapon.basicSword().getId());
        for (String id : props.getProperty("codex.weapons", "").split(",")) {
            if (!id.isBlank()) {
                discoveredWeapons.add(id.trim());
            }
        }
        hatchedPets.clear();
        for (String name : props.getProperty("codex.pets", "").split(",")) {
            for (Pet pet : Pet.values()) {
                if (pet.name().equals(name.trim())) {
                    hatchedPets.add(pet);
                }
            }
        }
        bossDefeats.clear();
        for (String token : props.getProperty("codex.bosses", "").split(",")) {
            String[] parts = token.trim().split(":");
            if (parts.length == 2 && !parts[0].isBlank()) {
                try {
                    int cnt = Integer.parseInt(parts[1]);
                    if (cnt > 0) {
                        bossDefeats.put(parts[0], cnt);
                    }
                } catch (NumberFormatException ignored) { }
            }
        }
        unlockedAchievements.clear();
        for (String name : props.getProperty("codex.achievements", "").split(",")) {
            for (Achievement ach : Achievement.values()) {
                if (ach.name().equals(name.trim())) {
                    unlockedAchievements.add(ach);
                }
            }
        }
        totalKills = parseInt(props, "codex.kills", 0);
        totalParries = parseInt(props, "codex.parries", 0);
        superEffectiveHits = parseInt(props, "codex.superEffective", 0);
        phaseTwoBossKills = parseInt(props, "codex.phaseTwoBossKills", 0);
        maxStageReached = parseInt(props, "codex.maxStage", 0);
    }

    private static int parseInt(Properties props, String key, int fallback) {
        try {
            return Integer.parseInt(props.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
