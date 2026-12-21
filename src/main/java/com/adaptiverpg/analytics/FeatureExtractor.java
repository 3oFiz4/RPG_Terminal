package com.adaptiverpg.analytics;

import com.adaptiverpg.combat.CombatActionType;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Extracts compact, low-correlation discrete observations from raw EncounterTelemetry
 * to minimize double-counting under the Naive Bayes conditional independence assumption.
 *
 * Importantly, raw reaction speed is NOT used as a skill proxy; only decision-time
 * consistency (coefficient of variation) is extracted when sufficient valid samples exist.
 */
public final class FeatureExtractor {

    public enum Feature {
        DAMAGE_EFFICIENCY,
        RESOURCE_EFFICIENCY,
        TACTICAL_ADAPTATION,
        SURVIVAL_OUTCOME,
        DECISION_CONSISTENCY,
        DECISION_PACE,
        SLIDER_PRECISION,
        DECISION_QUALITY
    }

    public enum Level {
        LOW,
        MEDIUM,
        HIGH
    }

    public Map<Feature, Optional<Level>> extract(EncounterTelemetry telemetry) {
        Map<Feature, Optional<Level>> features = new EnumMap<>(Feature.class);
        if (telemetry == null || !telemetry.isCompleted() || telemetry.getTotalTurns() < 2) {
            for (Feature f : Feature.values()) {
                features.put(f, Optional.empty());
            }
            return features;
        }

        features.put(Feature.DAMAGE_EFFICIENCY, extractDamageEfficiency(telemetry));
        features.put(Feature.RESOURCE_EFFICIENCY, extractResourceEfficiency(telemetry));
        features.put(Feature.TACTICAL_ADAPTATION, extractTacticalAdaptation(telemetry));
        features.put(Feature.SURVIVAL_OUTCOME, extractSurvivalOutcome(telemetry));
        features.put(Feature.DECISION_CONSISTENCY, extractDecisionConsistency(telemetry));
        features.put(Feature.DECISION_PACE, extractDecisionPace(telemetry));
        features.put(Feature.SLIDER_PRECISION, extractSliderPrecision(telemetry));
        features.put(Feature.DECISION_QUALITY, extractDecisionQuality(telemetry));
        return features;
    }

    private Optional<Level> extractDamageEfficiency(EncounterTelemetry t) {
        double ratio = t.getDamageEfficiency();
        if (ratio >= 2.2) {
            return Optional.of(Level.HIGH);
        }
        if (ratio >= 1.15) {
            return Optional.of(Level.MEDIUM);
        }
        return Optional.of(Level.LOW);
    }

    private Optional<Level> extractResourceEfficiency(EncounterTelemetry t) {
        double abilityEff = Double.isNaN(t.getAbilityEffectivenessRate()) ? 0.5 : t.getAbilityEffectivenessRate();
        double score = (0.45 * t.getRemainingHpRatio())
            + (0.25 * t.getRemainingMpRatio())
            + (0.30 * abilityEff);
        if (score >= 0.68) {
            return Optional.of(Level.HIGH);
        }
        if (score >= 0.42) {
            return Optional.of(Level.MEDIUM);
        }
        return Optional.of(Level.LOW);
    }

    private Optional<Level> extractTacticalAdaptation(EncounterTelemetry t) {
        int actionDiversity = t.getActionCounts().keySet().stream()
            .filter(type -> type != CombatActionType.FLEE)
            .mapToInt(k -> 1)
            .sum();

        double ineffectiveRatio = (double) t.getRepeatedIneffectiveActions() / Math.max(1, t.getTotalTurns());
        double counterplayRate = t.getCounterplayOpportunities() > 0
            ? (double) t.getCounterplaySuccesses() / t.getCounterplayOpportunities()
            : 0.5;
        double shiftAdaptRate = t.getEnemyTacticShifts() > 0
            ? (double) t.getAdaptationsAfterShift() / t.getEnemyTacticShifts()
            : 0.5;

        double composite = (0.35 * counterplayRate)
            + (0.30 * shiftAdaptRate)
            + (0.20 * Math.min(1.0, actionDiversity / 3.0))
            + (0.15 * Math.max(0.0, 1.0 - ineffectiveRatio * 2.0));

        if (composite >= 0.68) {
            return Optional.of(Level.HIGH);
        }
        if (composite >= 0.42) {
            return Optional.of(Level.MEDIUM);
        }
        return Optional.of(Level.LOW);
    }

    private Optional<Level> extractSurvivalOutcome(EncounterTelemetry t) {
        if (!t.isVictory()) {
            return Optional.of(Level.LOW);
        }
        if (t.getRemainingHpRatio() >= 0.55) {
            return Optional.of(Level.HIGH);
        }
        return Optional.of(Level.MEDIUM);
    }

    /**
     * Evaluates consistency of valid actionable decision times via coefficient of variation (CV).
     * A slow, methodical player with steady pacing scores HIGH consistency just like a fast,
     * steady player—avoiding any bias that equates speed with skill.
     */
    private Optional<Level> extractDecisionConsistency(EncounterTelemetry t) {
        List<Long> samples = t.getValidReactionTimesMs();
        if (samples.size() < 3) {
            return Optional.empty();
        }
        double mean = 0.0;
        for (long v : samples) {
            mean += v;
        }
        mean /= samples.size();
        if (mean <= 0.0) {
            return Optional.empty();
        }
        double variance = 0.0;
        for (long v : samples) {
            double diff = v - mean;
            variance += diff * diff;
        }
        double stdDev = Math.sqrt(variance / samples.size());
        double cv = stdDev / mean;

        if (cv <= 0.45) {
            return Optional.of(Level.HIGH);
        }
        if (cv <= 0.85) {
            return Optional.of(Level.MEDIUM);
        }
        return Optional.of(Level.LOW);
    }

    /**
     * Mengevaluasi tempo keputusan pemain secara cerdas: kecepatan tinggi HANYA dihitung
     * sebagai sinyal mahir (HIGH) jika didukung efisiensi tempur & kualitas keputusan yang baik.
     * Klik cepat tanpa strategi tidak akan menaikkan kesulitan secara prematur.
     */
    private Optional<Level> extractDecisionPace(EncounterTelemetry t) {
        List<Long> samples = t.getValidReactionTimesMs();
        if (samples.size() < 2) {
            return Optional.empty();
        }
        double mean = 0.0;
        for (long v : samples) {
            mean += v;
        }
        mean /= samples.size();

        boolean sliderSolid = Double.isNaN(t.getSliderAccuracy()) || t.getSliderAccuracy() >= 0.60;
        boolean decisionSolid = Double.isNaN(t.getSmartDecisionRate()) || t.getSmartDecisionRate() >= 0.60;
        boolean backedByMastery = t.isVictory()
            && t.getDamageEfficiency() >= 1.50
            && sliderSolid
            && decisionSolid;

        if (mean <= 1150.0 && backedByMastery) {
            return Optional.of(Level.HIGH);
        }
        if (mean <= 1400.0 && !t.isVictory()) {
            return Optional.of(Level.LOW);
        }
        if (mean <= 3200.0) {
            return Optional.of(Level.MEDIUM);
        }
        return Optional.of(Level.LOW);
    }

    /**
     * Evaluates how often the player lands vs misses the Yellow bar on interactive sliders.
     * Returns empty when no interactive sliders were used (e.g. headless simulation).
     */
    private Optional<Level> extractSliderPrecision(EncounterTelemetry t) {
        double acc = t.getSliderAccuracy();
        if (Double.isNaN(acc) || t.getSliderAttempts() < 1) {
            return Optional.empty();
        }
        if (acc >= 0.72) {
            return Optional.of(Level.HIGH);
        }
        if (acc >= 0.40) {
            return Optional.of(Level.MEDIUM);
        }
        return Optional.of(Level.LOW);
    }

    /**
     * Evaluates what choices the player made in context (smart counterplay, timely healing/guarding,
     * and avoiding ineffective button-mashing).
     */
    private Optional<Level> extractDecisionQuality(EncounterTelemetry t) {
        double smartRate = t.getSmartDecisionRate();
        int diversity = t.getActionCounts().keySet().stream()
            .filter(type -> type != CombatActionType.FLEE)
            .mapToInt(k -> 1)
            .sum();
        double baseSmart = Double.isNaN(smartRate)
            ? Math.max(0.0, 1.0 - ((double) t.getRepeatedIneffectiveActions() / Math.max(1, t.getTotalTurns())))
            : smartRate;
        double composite = (0.70 * baseSmart) + (0.30 * Math.min(1.0, diversity / 3.0));
        if (composite >= 0.72) {
            return Optional.of(Level.HIGH);
        }
        if (composite >= 0.44) {
            return Optional.of(Level.MEDIUM);
        }
        return Optional.of(Level.LOW);
    }
}
