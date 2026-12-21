package com.adaptiverpg.analytics;

import com.adaptiverpg.ai.EnemyIntent;
import com.adaptiverpg.combat.CombatActionType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Aggregates raw EncounterTelemetry records, Bayesian skill curve history,
 * and Enemy AI tactical counter explanations across a play session.
 */
public final class PlayerTelemetry {

    public record SkillHistoryPoint(
        int encounterIndex,
        String enemyName,
        boolean victory,
        double expectedSkill,
        double difficultyScalar,
        DifficultyTier tier,
        double pBeginner,
        double pIntermediate,
        double pAdvanced
    ) {}

    public record AiDecisionRecord(String enemyName, EnemyIntent intent, String reason) {}

    private static final int MAX_AI_REASONS = 16;

    private final List<EncounterTelemetry> history = new ArrayList<>();
    private final List<SkillHistoryPoint> skillCurve = new ArrayList<>();
    private final Deque<AiDecisionRecord> aiDecisions = new ArrayDeque<>();
    private long promptStartTimeNanos = -1L;

    /**
     * Marks the exact moment an actionable combat decision prompt becomes active.
     * Must NOT be called during menus, exploration, or dialogue reading.
     */
    public void markActionablePromptShown() {
        this.promptStartTimeNanos = System.nanoTime();
    }

    /**
     * Computes elapsed milliseconds since the actionable prompt was shown and resets the timer.
     */
    public long consumeActionableReactionMs() {
        if (promptStartTimeNanos < 0L) {
            return -1L;
        }
        long elapsedMs = (System.nanoTime() - promptStartTimeNanos) / 1_000_000L;
        promptStartTimeNanos = -1L;
        return elapsedMs;
    }

    public void clearPromptTimer() {
        this.promptStartTimeNanos = -1L;
    }

    public void recordEncounter(EncounterTelemetry encounter) {
        Objects.requireNonNull(encounter);
        if (!encounter.isCompleted()) {
            throw new IllegalArgumentException("Only completed encounters may be recorded.");
        }
        history.add(encounter);
    }

    public List<EncounterTelemetry> getHistory() {
        return Collections.unmodifiableList(history);
    }

    public int getCompletedEncounterCount() {
        return history.size();
    }

    public int getVictoryCount() {
        int wins = 0;
        for (EncounterTelemetry e : history) {
            if (e.isVictory()) {
                wins++;
            }
        }
        return wins;
    }

    public void recordSkillSnapshot(
        String enemyName,
        boolean victory,
        PlayerSkillModel model,
        DifficultyProfile profile
    ) {
        if (model == null || profile == null) {
            return;
        }
        skillCurve.add(new SkillHistoryPoint(
            skillCurve.size() + 1,
            enemyName == null ? "Musuh" : enemyName,
            victory,
            model.getExpectedSkillScore(),
            profile.scalarLevel(),
            profile.getTier(),
            model.probabilityOf(SkillLevel.BEGINNER),
            model.probabilityOf(SkillLevel.INTERMEDIATE),
            model.probabilityOf(SkillLevel.ADVANCED)
        ));
    }

    public List<SkillHistoryPoint> getSkillCurve() {
        return Collections.unmodifiableList(skillCurve);
    }

    public void recordAiDecision(String enemyName, EnemyIntent intent, String reason) {
        if (intent == null || reason == null || reason.isBlank()) {
            return;
        }
        aiDecisions.addLast(new AiDecisionRecord(enemyName == null ? "Musuh" : enemyName, intent, reason));
        while (aiDecisions.size() > MAX_AI_REASONS) {
            aiDecisions.removeFirst();
        }
    }

    public List<AiDecisionRecord> getAiDecisions() {
        return List.copyOf(aiDecisions);
    }

    public Map<CombatActionType, Integer> getAggregatedActionCounts() {
        Map<CombatActionType, Integer> totals = new EnumMap<>(CombatActionType.class);
        for (CombatActionType type : CombatActionType.values()) {
            totals.put(type, 0);
        }
        for (EncounterTelemetry e : history) {
            for (Map.Entry<CombatActionType, Integer> entry : e.getActionCounts().entrySet()) {
                totals.merge(entry.getKey(), entry.getValue(), Integer::sum);
            }
        }
        return Collections.unmodifiableMap(totals);
    }

    public int getTotalParryAttempts() {
        int sum = 0;
        for (EncounterTelemetry e : history) {
            sum += e.getParryAttempts();
        }
        return sum;
    }

    public int getTotalParrySuccesses() {
        int sum = 0;
        for (EncounterTelemetry e : history) {
            sum += e.getParrySuccesses();
        }
        return sum;
    }

    public double getOverallParryAccuracy() {
        int attempts = getTotalParryAttempts();
        return attempts == 0 ? Double.NaN : (double) getTotalParrySuccesses() / attempts;
    }

    public int getTotalSliderAttempts() {
        int sum = 0;
        for (EncounterTelemetry e : history) {
            sum += e.getSliderAttempts();
        }
        return sum;
    }

    public int getTotalSliderHits() {
        int sum = 0;
        for (EncounterTelemetry e : history) {
            sum += e.getSliderHits();
        }
        return sum;
    }

    public double getOverallSliderAccuracy() {
        int attempts = getTotalSliderAttempts();
        return attempts == 0 ? Double.NaN : (double) getTotalSliderHits() / attempts;
    }

    public void resetSession() {
        history.clear();
        skillCurve.clear();
        aiDecisions.clear();
        promptStartTimeNanos = -1L;
    }
}
