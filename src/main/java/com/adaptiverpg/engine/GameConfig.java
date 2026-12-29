package com.adaptiverpg.engine;

import com.adaptiverpg.renderer.RenderMode;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Immutable configuration for rendering, Bayesian priors, and difficulty bounds.
 */
public final class GameConfig {

    public enum DifficultyMode {
        ADAPTIVE,
        FIXED_EASY,
        FIXED_NORMAL,
        FIXED_HARD,
        FIXED_EXTREME,
        FIXED_APOLLYON
    }

    private final RenderMode initialRenderMode;
    private final DifficultyMode difficultyMode;
    private final double priorBeginner;
    private final double priorIntermediate;
    private final double priorAdvanced;
    private final double laplaceSmoothingAlpha;
    private final int minEncountersBeforeAdaptation;
    private final double minDifficultyScale;
    private final double maxDifficultyScale;
    private final double maxStepPerEncounter;
    private final double hysteresisBand;
    private final Path saveFilePath;
    private final boolean soundEnabled;
    private final boolean promptPlayerName;

    private GameConfig(Builder builder) {
        this.initialRenderMode = builder.initialRenderMode;
        this.difficultyMode = builder.difficultyMode;
        this.priorBeginner = builder.priorBeginner;
        this.priorIntermediate = builder.priorIntermediate;
        this.priorAdvanced = builder.priorAdvanced;
        this.laplaceSmoothingAlpha = builder.laplaceSmoothingAlpha;
        this.minEncountersBeforeAdaptation = builder.minEncountersBeforeAdaptation;
        this.minDifficultyScale = builder.minDifficultyScale;
        this.maxDifficultyScale = builder.maxDifficultyScale;
        this.maxStepPerEncounter = builder.maxStepPerEncounter;
        this.hysteresisBand = builder.hysteresisBand;
        this.saveFilePath = builder.saveFilePath;
        this.soundEnabled = builder.soundEnabled;
        this.promptPlayerName = builder.promptPlayerName;
    }

    public static GameConfig defaults() {
        return new Builder().build();
    }

    public RenderMode getInitialRenderMode() { return initialRenderMode; }
    public DifficultyMode getDifficultyMode() { return difficultyMode; }
    public double getPriorBeginner() { return priorBeginner; }
    public double getPriorIntermediate() { return priorIntermediate; }
    public double getPriorAdvanced() { return priorAdvanced; }
    public double getLaplaceSmoothingAlpha() { return laplaceSmoothingAlpha; }
    public int getMinEncountersBeforeAdaptation() { return minEncountersBeforeAdaptation; }
    public double getMinDifficultyScale() { return minDifficultyScale; }
    public double getMaxDifficultyScale() { return maxDifficultyScale; }
    public double getMaxStepPerEncounter() { return maxStepPerEncounter; }
    public double getHysteresisBand() { return hysteresisBand; }
    public Path getSaveFilePath() { return saveFilePath; }
    public boolean isSoundEnabled() { return soundEnabled; }
    public boolean isPromptPlayerName() { return promptPlayerName; }

    public static final class Builder {
        private RenderMode initialRenderMode = RenderMode.COLORED_BLOCKS;
        private DifficultyMode difficultyMode = DifficultyMode.ADAPTIVE;
        private double priorBeginner = 0.50;
        private double priorIntermediate = 0.35;
        private double priorAdvanced = 0.15;
        private double laplaceSmoothingAlpha = 1.0;
        private int minEncountersBeforeAdaptation = 1;
        private double minDifficultyScale = 0.65;
        private double maxDifficultyScale = 2.30;
        private double maxStepPerEncounter = 0.14;
        private double hysteresisBand = 0.03;
        private Path saveFilePath = Path.of("saves", "rpg_save.properties");
        private boolean soundEnabled = false;
        private boolean promptPlayerName = false;

        public Builder initialRenderMode(RenderMode mode) {
            this.initialRenderMode = Objects.requireNonNull(mode);
            return this;
        }

        public Builder difficultyMode(DifficultyMode mode) {
            this.difficultyMode = Objects.requireNonNull(mode);
            return this;
        }

        public Builder priors(double beginner, double intermediate, double advanced) {
            if (beginner <= 0 || intermediate <= 0 || advanced <= 0) {
                throw new IllegalArgumentException("Prior probabilities must be strictly positive.");
            }
            double sum = beginner + intermediate + advanced;
            this.priorBeginner = beginner / sum;
            this.priorIntermediate = intermediate / sum;
            this.priorAdvanced = advanced / sum;
            return this;
        }

        public Builder laplaceSmoothingAlpha(double alpha) {
            if (alpha <= 0) {
                throw new IllegalArgumentException("Laplace smoothing alpha must be positive.");
            }
            this.laplaceSmoothingAlpha = alpha;
            return this;
        }

        public Builder minEncountersBeforeAdaptation(int minEncounters) {
            if (minEncounters < 0) {
                throw new IllegalArgumentException("Minimum encounters cannot be negative.");
            }
            this.minEncountersBeforeAdaptation = minEncounters;
            return this;
        }

        public Builder difficultyBounds(double minScale, double maxScale) {
            if (minScale <= 0 || maxScale <= minScale) {
                throw new IllegalArgumentException("Invalid difficulty bounds.");
            }
            this.minDifficultyScale = minScale;
            this.maxDifficultyScale = maxScale;
            return this;
        }

        public Builder maxStepPerEncounter(double maxStep) {
            if (maxStep <= 0) {
                throw new IllegalArgumentException("Max step must be positive.");
            }
            this.maxStepPerEncounter = maxStep;
            return this;
        }

        public Builder hysteresisBand(double band) {
            if (band < 0) {
                throw new IllegalArgumentException("Hysteresis band cannot be negative.");
            }
            this.hysteresisBand = band;
            return this;
        }

        public Builder saveFilePath(Path path) {
            this.saveFilePath = Objects.requireNonNull(path);
            return this;
        }

        public Builder soundEnabled(boolean soundEnabled) {
            this.soundEnabled = soundEnabled;
            return this;
        }

        public Builder promptPlayerName(boolean promptPlayerName) {
            this.promptPlayerName = promptPlayerName;
            return this;
        }

        public GameConfig build() {
            return new GameConfig(this);
        }
    }
}
