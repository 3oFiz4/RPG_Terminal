package com.adaptiverpg.analytics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Aggregates raw EncounterTelemetry records across a play session.
 * Contains no Bayesian inference logic.
 */
public final class PlayerTelemetry {

    private final List<EncounterTelemetry> history = new ArrayList<>();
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
}
