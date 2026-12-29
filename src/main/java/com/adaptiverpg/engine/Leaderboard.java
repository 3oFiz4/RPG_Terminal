package com.adaptiverpg.engine;

import com.adaptiverpg.analytics.DifficultyTier;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

/**
 * Local personal-best leaderboard that ranks and persists the player's top runs.
 */
public final class Leaderboard {

    public static final int MAX_ENTRIES = 10;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public record RunRecord(
        String playerName,
        int score,
        int stageReached,
        int playerLevel,
        int gold,
        int kills,
        int bossesDefeated,
        String difficultyTier,
        String outcome,
        long durationSeconds,
        String recordedAt
    ) {
        public RunRecord {
            playerName = sanitizePlayerName(playerName);
            difficultyTier = difficultyTier == null || difficultyTier.isBlank() ? "Skilled" : difficultyTier;
            outcome = outcome == null || outcome.isBlank() ? "GAME OVER" : outcome;
            recordedAt = recordedAt == null || recordedAt.isBlank() ? LocalDateTime.now().format(DATE_FORMAT) : recordedAt;
        }
    }

    public static String sanitizePlayerName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Hero";
        }
        String trimmed = raw.trim();
        return trimmed.length() > 14 ? trimmed.substring(0, 14) : trimmed;
    }

    private static final Comparator<RunRecord> RANK_ORDER = Comparator
        .comparingInt(RunRecord::score).reversed()
        .thenComparing(Comparator.comparingInt(RunRecord::stageReached).reversed())
        .thenComparing(Comparator.comparingInt(RunRecord::playerLevel).reversed())
        .thenComparing(Comparator.comparingInt(RunRecord::bossesDefeated).reversed())
        .thenComparing(RunRecord::recordedAt, Comparator.reverseOrder());

    private final Path storagePath;
    private final List<RunRecord> records = new ArrayList<>();
    private int totalRunsRecorded = 0;

    public Leaderboard(Path storagePath) {
        this.storagePath = Objects.requireNonNull(storagePath, "storagePath must not be null");
    }

    public static Path defaultPathForSave(Path saveFilePath) {
        if (saveFilePath == null) {
            return Path.of("saves", "leaderboard.properties");
        }
        return saveFilePath.resolveSibling("leaderboard.properties");
    }

    /**
     * Computes a transparent, deterministic run score so players can compare runs.
     */
    public static int calculateScore(
        int stageReached,
        int playerLevel,
        int gold,
        int kills,
        int bossesDefeated,
        DifficultyTier tier,
        boolean victory
    ) {
        int base = Math.max(1, stageReached) * 500
            + Math.max(1, playerLevel) * 150
            + Math.max(0, kills) * 75
            + Math.max(0, bossesDefeated) * 600
            + Math.max(0, gold) * 2
            + (victory ? 1000 : 0);

        double tierMultiplier = tier == null ? 1.0 : switch (tier) {
            case NOOB -> 0.85;
            case AMATEUR -> 0.95;
            case SKILLED -> 1.00;
            case PRO -> 1.15;
            case ADVANCED -> 1.30;
            case EXTREME -> 1.50;
            case DEMONIC -> 1.75;
            case APOLLYON -> 2.00;
        };
        return (int) Math.round(base * tierMultiplier);
    }

    /**
     * Records a completed or milestone run, updates ranking, and returns 1-based rank if it made the top list (0 otherwise).
     */
    public int recordRun(
        int stageReached,
        int playerLevel,
        int gold,
        int kills,
        int bossesDefeated,
        DifficultyTier tier,
        String outcome,
        long durationSeconds
    ) {
        return recordRun("Hero", stageReached, playerLevel, gold, kills, bossesDefeated, tier, outcome, durationSeconds);
    }

    public int recordRun(
        String playerName,
        int stageReached,
        int playerLevel,
        int gold,
        int kills,
        int bossesDefeated,
        DifficultyTier tier,
        String outcome,
        long durationSeconds
    ) {
        int score = calculateScore(
            stageReached,
            playerLevel,
            gold,
            kills,
            bossesDefeated,
            tier,
            "VICTORY".equalsIgnoreCase(outcome)
        );
        RunRecord entry = new RunRecord(
            sanitizePlayerName(playerName),
            score,
            Math.max(1, stageReached),
            Math.max(1, playerLevel),
            Math.max(0, gold),
            Math.max(0, kills),
            Math.max(0, bossesDefeated),
            tier == null ? "Skilled" : tier.getDisplayName(),
            outcome,
            Math.max(0L, durationSeconds),
            LocalDateTime.now().format(DATE_FORMAT)
        );
        return addRecord(entry);
    }

    public int addRecord(RunRecord entry) {
        Objects.requireNonNull(entry, "entry must not be null");
        totalRunsRecorded++;
        records.add(entry);
        records.sort(RANK_ORDER);
        if (records.size() > MAX_ENTRIES) {
            records.subList(MAX_ENTRIES, records.size()).clear();
        }
        int index = records.indexOf(entry);
        return index >= 0 ? index + 1 : 0;
    }

    public List<RunRecord> getTopRecords() {
        return Collections.unmodifiableList(records);
    }

    public Optional<RunRecord> getBestRecord() {
        return records.isEmpty() ? Optional.empty() : Optional.of(records.get(0));
    }

    public int getTotalRunsRecorded() {
        return totalRunsRecorded;
    }

    public int getHighestStage() {
        return records.stream().mapToInt(RunRecord::stageReached).max().orElse(0);
    }

    public int getHighestLevel() {
        return records.stream().mapToInt(RunRecord::playerLevel).max().orElse(0);
    }

    public int getMostKills() {
        return records.stream().mapToInt(RunRecord::kills).max().orElse(0);
    }

    public Path getStoragePath() {
        return storagePath;
    }

    public void save() throws IOException {
        Path parent = storagePath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Properties props = new Properties();
        props.setProperty("meta.totalRuns", String.valueOf(totalRunsRecorded));
        props.setProperty("meta.count", String.valueOf(records.size()));
        for (int i = 0; i < records.size(); i++) {
            RunRecord r = records.get(i);
            String prefix = "entry." + i + ".";
            props.setProperty(prefix + "player", r.playerName());
            props.setProperty(prefix + "score", String.valueOf(r.score()));
            props.setProperty(prefix + "stage", String.valueOf(r.stageReached()));
            props.setProperty(prefix + "level", String.valueOf(r.playerLevel()));
            props.setProperty(prefix + "gold", String.valueOf(r.gold()));
            props.setProperty(prefix + "kills", String.valueOf(r.kills()));
            props.setProperty(prefix + "bosses", String.valueOf(r.bossesDefeated()));
            props.setProperty(prefix + "tier", r.difficultyTier());
            props.setProperty(prefix + "outcome", r.outcome());
            props.setProperty(prefix + "duration", String.valueOf(r.durationSeconds()));
            props.setProperty(prefix + "date", r.recordedAt());
        }
        try (OutputStream out = Files.newOutputStream(storagePath)) {
            props.store(out, "Adaptive Terminal RPG Personal Best Leaderboard");
        }
    }

    public boolean load() throws IOException {
        if (!Files.exists(storagePath)) {
            return false;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(storagePath)) {
            props.load(in);
        }
        records.clear();
        totalRunsRecorded = parseInt(props, "meta.totalRuns", 0);
        int count = Math.min(MAX_ENTRIES, Math.max(0, parseInt(props, "meta.count", 0)));
        for (int i = 0; i < count; i++) {
            String prefix = "entry." + i + ".";
            RunRecord r = new RunRecord(
                props.getProperty(prefix + "player", "Hero"),
                parseInt(props, prefix + "score", 0),
                parseInt(props, prefix + "stage", 1),
                parseInt(props, prefix + "level", 1),
                parseInt(props, prefix + "gold", 0),
                parseInt(props, prefix + "kills", 0),
                parseInt(props, prefix + "bosses", 0),
                props.getProperty(prefix + "tier", "Skilled"),
                props.getProperty(prefix + "outcome", "GAME OVER"),
                parseLong(props, prefix + "duration", 0L),
                props.getProperty(prefix + "date", "-")
            );
            records.add(r);
        }
        records.sort(RANK_ORDER);
        if (totalRunsRecorded < records.size()) {
            totalRunsRecorded = records.size();
        }
        return true;
    }

    public static String formatDuration(long seconds) {
        long s = Math.max(0L, seconds);
        long mins = s / 60;
        long rem = s % 60;
        return String.format("%02d:%02d", mins, rem);
    }

    private static int parseInt(Properties props, String key, int fallback) {
        try {
            return Integer.parseInt(props.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static long parseLong(Properties props, String key, long fallback) {
        try {
            return Long.parseLong(props.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
