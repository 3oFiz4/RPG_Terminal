package com.adaptiverpg.analytics;

import com.adaptiverpg.engine.GameConfig;

import java.util.Objects;

/**
 * Translates Bayesian player-skill posteriors into bounded, smooth difficulty profiles.
 *
 * Safeguards:
 * - Minimum encounter threshold before leaving baseline difficulty.
 * - Confidence-aware damping so uncertain estimates make smaller adjustments.
 * - Maximum step cap per update so a single victory/defeat cannot cause a spike.
 * - Hysteresis deadband to prevent rapid back-and-forth oscillation.
 * - Optional fixed-difficulty mode bypassing adaptive updates.
 */
public final class DifficultyController {

    private final GameConfig config;
    private GameConfig.DifficultyMode mode;
    private double currentScalar;
    private int lastDirection; // -1 decreasing, 0 neutral, +1 increasing

    public DifficultyController(GameConfig config) {
        this.config = Objects.requireNonNull(config);
        this.mode = config.getDifficultyMode();
        this.currentScalar = baselineForMode(this.mode);
        this.lastDirection = 0;
    }

    private double baselineForMode(GameConfig.DifficultyMode m) {
        return switch (m) {
            case FIXED_EASY -> 0.80;
            case FIXED_NORMAL, ADAPTIVE -> 1.00;
            case FIXED_HARD -> 1.35;
            case FIXED_EXTREME -> 1.75;
            case FIXED_APOLLYON -> 2.30;
        };
    }

    public GameConfig.DifficultyMode getMode() {
        return mode;
    }

    public void setMode(GameConfig.DifficultyMode newMode) {
        this.mode = Objects.requireNonNull(newMode);
        if (newMode != GameConfig.DifficultyMode.ADAPTIVE) {
            this.currentScalar = baselineForMode(newMode);
            this.lastDirection = 0;
        }
    }

    public GameConfig.DifficultyMode cycleMode() {
        GameConfig.DifficultyMode[] modes = GameConfig.DifficultyMode.values();
        GameConfig.DifficultyMode next = modes[(mode.ordinal() + 1) % modes.length];
        setMode(next);
        return next;
    }

    public double getCurrentScalar() {
        return currentScalar;
    }

    public DifficultyProfile getCurrentProfile() {
        return DifficultyProfile.fromScalar(currentScalar);
    }

    public void restoreScalar(double scalar) {
        this.currentScalar = clamp(scalar);
    }

    /**
     * Recomputes the difficulty profile from the current Bayesian skill model.
     */
    public DifficultyProfile update(PlayerSkillModel skillModel) {
        return update(skillModel, true, 0.75);
    }

    /**
     * Recomputes difficulty with gentle anti-pressure damping so defeats or narrow survivals
     * relieve pressure instead of spiking difficulty unfairly.
     */
    public DifficultyProfile update(PlayerSkillModel skillModel, boolean lastVictory, double lastRemainingHpRatio) {
        Objects.requireNonNull(skillModel);

        if (mode != GameConfig.DifficultyMode.ADAPTIVE) {
            this.currentScalar = baselineForMode(mode);
            return getCurrentProfile();
        }

        // Minimum encounter threshold
        if (skillModel.getObservationUpdates() < config.getMinEncountersBeforeAdaptation()) {
            return getCurrentProfile();
        }

        double expectedSkill = skillModel.getExpectedSkillScore(); // [0.0, 1.0]
        double minScale = config.getMinDifficultyScale();
        double maxScale = config.getMaxDifficultyScale();
        double targetScalar;
        if (maxScale > 1.50) {
            double midScale = Math.min(maxScale, Math.max(minScale, 1.05));
            targetScalar = expectedSkill <= 0.5
                ? minScale + (expectedSkill / 0.5) * (midScale - minScale)
                : midScale + ((expectedSkill - 0.5) / 0.5) * (maxScale - midScale);
        } else {
            targetScalar = minScale + expectedSkill * (maxScale - minScale);
        }

        double delta = targetScalar - currentScalar;
        double requiredBand = config.getHysteresisBand();

        // Anti-oscillation: require a slightly wider deadband when reversing direction
        int proposedDirection = delta > 0 ? 1 : (delta < 0 ? -1 : 0);
        if (lastDirection != 0 && proposedDirection != 0 && proposedDirection != lastDirection) {
            requiredBand *= 1.5;
        }

        if (Math.abs(delta) < requiredBand && lastVictory) {
            return getCurrentProfile();
        }

        // Confidence-aware damping: low confidence scales down the adjustment step
        double confidenceWeight = 0.25 + (0.75 * skillModel.getConfidence());
        double dampedStep = delta * confidenceWeight;

        // Enforce gradual maximum step per encounter
        double maxStep = config.getMaxStepPerEncounter();
        double boundedStep = Math.max(-maxStep, Math.min(maxStep, dampedStep));

        // Gentle mercy / anti-pressure guard: never escalate after a defeat or narrow scrape
        if (!lastVictory) {
            boundedStep = Math.min(-0.06, boundedStep);
        } else if (lastRemainingHpRatio < 0.30 && boundedStep > 0.03) {
            boundedStep = 0.03;
        }

        this.currentScalar = clamp(this.currentScalar + boundedStep);
        this.lastDirection = boundedStep > 0 ? 1 : (boundedStep < 0 ? -1 : lastDirection);
        return getCurrentProfile();
    }

    private double clamp(double value) {
        return Math.max(config.getMinDifficultyScale(), Math.min(config.getMaxDifficultyScale(), value));
    }
}
