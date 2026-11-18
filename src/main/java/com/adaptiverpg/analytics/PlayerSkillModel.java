package com.adaptiverpg.analytics;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable posterior probability distribution over latent player skill levels.
 */
public final class PlayerSkillModel {

    private final Map<SkillLevel, Double> posterior;
    private final int observationUpdates;

    public PlayerSkillModel(Map<SkillLevel, Double> posterior, int observationUpdates) {
        Objects.requireNonNull(posterior);
        EnumMap<SkillLevel, Double> copy = new EnumMap<>(SkillLevel.class);
        double sum = 0.0;
        for (SkillLevel level : SkillLevel.values()) {
            double p = posterior.getOrDefault(level, 0.0);
            if (Double.isNaN(p) || Double.isInfinite(p) || p < 0.0) {
                throw new IllegalArgumentException("Invalid probability for " + level + ": " + p);
            }
            copy.put(level, p);
            sum += p;
        }
        if (sum <= 0.0) {
            throw new IllegalArgumentException("Posterior probability sum must be positive.");
        }
        for (SkillLevel level : SkillLevel.values()) {
            copy.put(level, copy.get(level) / sum);
        }
        this.posterior = Collections.unmodifiableMap(copy);
        this.observationUpdates = Math.max(0, observationUpdates);
    }

    public double probabilityOf(SkillLevel level) {
        return posterior.get(level);
    }

    public Map<SkillLevel, Double> getPosterior() {
        return posterior;
    }

    public int getObservationUpdates() {
        return observationUpdates;
    }

    public SkillLevel getMostLikelySkill() {
        SkillLevel best = SkillLevel.BEGINNER;
        double max = -1.0;
        for (SkillLevel level : SkillLevel.values()) {
            double p = posterior.get(level);
            if (p > max) {
                max = p;
                best = level;
            }
        }
        return best;
    }

    /**
     * Expected skill score on [0.0, 1.0]: 0.0*P(Beginner) + 0.5*P(Intermediate) + 1.0*P(Advanced).
     */
    public double getExpectedSkillScore() {
        double score = 0.0;
        for (SkillLevel level : SkillLevel.values()) {
            score += posterior.get(level) * level.getNumericWeight();
        }
        return score;
    }

    /**
     * Normalized certainty in [0.0, 1.0] computed as 1 - H(P) / log(K).
     * Equals 0.0 for a uniform distribution and 1.0 for a point mass.
     */
    public double getConfidence() {
        double entropy = 0.0;
        for (SkillLevel level : SkillLevel.values()) {
            double p = posterior.get(level);
            if (p > 1e-12) {
                entropy -= p * Math.log(p);
            }
        }
        double maxEntropy = Math.log(SkillLevel.values().length);
        return Math.max(0.0, Math.min(1.0, 1.0 - (entropy / maxEntropy)));
    }
}
