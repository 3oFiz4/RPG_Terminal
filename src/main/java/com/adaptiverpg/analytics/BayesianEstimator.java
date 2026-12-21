package com.adaptiverpg.analytics;

import com.adaptiverpg.engine.GameConfig;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Probabilistic Naive Bayes player-skill estimator operating in log-space for numerical stability.
 *
 * Statistical Assumptions & Calibration Notice:
 * 1. Conditional Independence: Observed encounter features are modeled as conditionally independent
 *    given the latent SkillLevel. FeatureExtractor deliberately compresses correlated raw metrics
 *    into 5 orthogonal summary features to reduce double-counting.
 * 2. Initial Likelihood Parameters: The default pseudo-count likelihood tables are configurable
 *    initial domain priors and are NOT empirically calibrated. They should be updated via offline
 *    maximum-likelihood or Bayesian estimation once real playtest telemetry is collected.
 * 3. Laplace Smoothing: Adds alpha > 0 to every bin count so zero probabilities cannot collapse
 *    the posterior.
 * 4. Missing Observations: Optional.empty() features are skipped cleanly without penalizing any class.
 */
public final class BayesianEstimator {

    private static final int MIN_VALID_FEATURES_TO_UPDATE = 3;
    private static final double MIN_POSTERIOR_FLOOR = 1e-6;
    /** Faktor peluruhan ringan agar posterior tetap lentur jika performa pemain berubah. */
    private static final double RECENCY_RETENTION = 0.92;

    private final double smoothingAlpha;
    private final FeatureExtractor featureExtractor;
    private final Map<FeatureExtractor.Feature, Map<SkillLevel, Map<FeatureExtractor.Level, Double>>> likelihoodCounts;
    private final double[] initialLogPrior;
    private final double[] logPosterior;
    private int updateCount;

    public BayesianEstimator(GameConfig config) {
        this(
            config.getPriorBeginner(),
            config.getPriorIntermediate(),
            config.getPriorAdvanced(),
            config.getLaplaceSmoothingAlpha(),
            defaultInitialLikelihoodCounts()
        );
    }

    public BayesianEstimator(
        double priorBeginner,
        double priorIntermediate,
        double priorAdvanced,
        double smoothingAlpha,
        Map<FeatureExtractor.Feature, Map<SkillLevel, Map<FeatureExtractor.Level, Double>>> likelihoodCounts
    ) {
        if (priorBeginner <= 0 || priorIntermediate <= 0 || priorAdvanced <= 0) {
            throw new IllegalArgumentException("Prior probabilities must be strictly positive.");
        }
        if (smoothingAlpha <= 0) {
            throw new IllegalArgumentException("Laplace smoothing alpha must be positive.");
        }
        this.smoothingAlpha = smoothingAlpha;
        this.featureExtractor = new FeatureExtractor();
        this.likelihoodCounts = Objects.requireNonNull(likelihoodCounts);
        this.initialLogPrior = new double[SkillLevel.values().length];
        this.logPosterior = new double[SkillLevel.values().length];

        double sum = priorBeginner + priorIntermediate + priorAdvanced;
        this.initialLogPrior[SkillLevel.BEGINNER.ordinal()] = Math.log(priorBeginner / sum);
        this.initialLogPrior[SkillLevel.INTERMEDIATE.ordinal()] = Math.log(priorIntermediate / sum);
        this.initialLogPrior[SkillLevel.ADVANCED.ordinal()] = Math.log(priorAdvanced / sum);
        System.arraycopy(this.initialLogPrior, 0, this.logPosterior, 0, this.initialLogPrior.length);
        this.updateCount = 0;
    }

    /**
     * Updates the posterior from a completed EncounterTelemetry if sufficient valid evidence exists.
     *
     * @return true if the posterior was updated; false if evidence was insufficient.
     */
    public boolean updateFromEncounter(EncounterTelemetry telemetry) {
        Map<FeatureExtractor.Feature, Optional<FeatureExtractor.Level>> features = featureExtractor.extract(telemetry);
        return updateFromFeatures(features);
    }

    /**
     * Updates the posterior directly from extracted discrete features (skips missing observations).
     */
    public boolean updateFromFeatures(Map<FeatureExtractor.Feature, Optional<FeatureExtractor.Level>> features) {
        if (features == null || features.isEmpty()) {
            return false;
        }
        long presentCount = features.values().stream().filter(Optional::isPresent).count();
        if (presentCount < MIN_VALID_FEATURES_TO_UPDATE) {
            return false;
        }

        double[] nextLog = new double[SkillLevel.values().length];
        for (SkillLevel skill : SkillLevel.values()) {
            // Peluruhan lembut menuju prior menjaga posterior tidak terkunci permanen
            double lp = (RECENCY_RETENTION * logPosterior[skill.ordinal()])
                + ((1.0 - RECENCY_RETENTION) * initialLogPrior[skill.ordinal()]);
            for (Map.Entry<FeatureExtractor.Feature, Optional<FeatureExtractor.Level>> entry : features.entrySet()) {
                if (entry.getValue().isEmpty()) {
                    continue; // Observasi kosong: lewati dengan bersih
                }
                double likelihood = smoothedLikelihood(entry.getKey(), skill, entry.getValue().get());
                double weight = featureWeight(entry.getKey());
                lp += weight * Math.log(likelihood);
            }
            nextLog[skill.ordinal()] = lp;
        }

        normalizeLogSpaceInPlace(nextLog);
        System.arraycopy(nextLog, 0, this.logPosterior, 0, nextLog.length);
        this.updateCount++;
        return true;
    }

    /**
     * Bobot tempering per fitur agar korelasi antar fitur tidak membuat posterior melonjak terlalu cepat.
     * Tempo & konsistensi keputusan hanya berfungsi sebagai penyeimbang ringan, bukan penentu utama.
     */
    private static double featureWeight(FeatureExtractor.Feature feature) {
        return switch (feature) {
            case SLIDER_PRECISION -> 0.72;
            case DAMAGE_EFFICIENCY, TACTICAL_ADAPTATION, DECISION_QUALITY -> 0.65;
            case SURVIVAL_OUTCOME -> 0.60;
            case RESOURCE_EFFICIENCY -> 0.52;
            case DECISION_CONSISTENCY -> 0.24;
            case DECISION_PACE -> 0.20;
        };
    }

    public double smoothedLikelihood(
        FeatureExtractor.Feature feature,
        SkillLevel skill,
        FeatureExtractor.Level observedLevel
    ) {
        Map<SkillLevel, Map<FeatureExtractor.Level, Double>> bySkill = likelihoodCounts.get(feature);
        if (bySkill == null || !bySkill.containsKey(skill)) {
            return 1.0 / FeatureExtractor.Level.values().length;
        }
        Map<FeatureExtractor.Level, Double> counts = bySkill.get(skill);
        double total = 0.0;
        for (FeatureExtractor.Level lvl : FeatureExtractor.Level.values()) {
            total += counts.getOrDefault(lvl, 0.0);
        }
        double observedCount = counts.getOrDefault(observedLevel, 0.0);
        int numBins = FeatureExtractor.Level.values().length;
        return (observedCount + smoothingAlpha) / (total + (smoothingAlpha * numBins));
    }

    private void normalizeLogSpaceInPlace(double[] logProbs) {
        double maxLog = Double.NEGATIVE_INFINITY;
        for (double v : logProbs) {
            if (v > maxLog) {
                maxLog = v;
            }
        }
        double sumExp = 0.0;
        for (double v : logProbs) {
            sumExp += Math.exp(v - maxLog);
        }
        double logNorm = maxLog + Math.log(sumExp);

        // Apply tiny probability floor so the model stays adaptable if player skill changes over time
        double[] linear = new double[logProbs.length];
        double linearSum = 0.0;
        for (int i = 0; i < logProbs.length; i++) {
            linear[i] = Math.max(MIN_POSTERIOR_FLOOR, Math.exp(logProbs[i] - logNorm));
            linearSum += linear[i];
        }
        for (int i = 0; i < logProbs.length; i++) {
            logProbs[i] = Math.log(linear[i] / linearSum);
        }
    }

    public PlayerSkillModel getCurrentModel() {
        Map<SkillLevel, Double> probs = new EnumMap<>(SkillLevel.class);
        for (SkillLevel skill : SkillLevel.values()) {
            probs.put(skill, Math.exp(logPosterior[skill.ordinal()]));
        }
        return new PlayerSkillModel(probs, updateCount);
    }

    public void restoreState(double pBeginner, double pIntermediate, double pAdvanced, int updates) {
        double sum = Math.max(1e-9, pBeginner + pIntermediate + pAdvanced);
        this.logPosterior[SkillLevel.BEGINNER.ordinal()] = Math.log(Math.max(MIN_POSTERIOR_FLOOR, pBeginner / sum));
        this.logPosterior[SkillLevel.INTERMEDIATE.ordinal()] = Math.log(Math.max(MIN_POSTERIOR_FLOOR, pIntermediate / sum));
        this.logPosterior[SkillLevel.ADVANCED.ordinal()] = Math.log(Math.max(MIN_POSTERIOR_FLOOR, pAdvanced / sum));
        normalizeLogSpaceInPlace(this.logPosterior);
        this.updateCount = Math.max(0, updates);
    }

    /**
     * Configurable initial pseudo-count tables (not empirically validated; require playtest calibration).
     */
    public static Map<FeatureExtractor.Feature, Map<SkillLevel, Map<FeatureExtractor.Level, Double>>> defaultInitialLikelihoodCounts() {
        Map<FeatureExtractor.Feature, Map<SkillLevel, Map<FeatureExtractor.Level, Double>>> table =
            new EnumMap<>(FeatureExtractor.Feature.class);

        table.put(FeatureExtractor.Feature.DAMAGE_EFFICIENCY, skillTable(
            counts(6.0, 3.0, 1.0), // Beginner
            counts(2.0, 6.0, 2.0), // Intermediate
            counts(0.8, 2.2, 7.0)  // Advanced
        ));
        table.put(FeatureExtractor.Feature.RESOURCE_EFFICIENCY, skillTable(
            counts(6.0, 3.0, 1.0),
            counts(2.0, 5.5, 2.5),
            counts(0.8, 2.2, 7.0)
        ));
        table.put(FeatureExtractor.Feature.TACTICAL_ADAPTATION, skillTable(
            counts(6.5, 2.5, 1.0),
            counts(2.0, 5.5, 2.5),
            counts(0.8, 2.2, 7.0)
        ));
        table.put(FeatureExtractor.Feature.SURVIVAL_OUTCOME, skillTable(
            counts(5.5, 3.0, 1.5),
            counts(2.0, 5.0, 3.0),
            counts(0.8, 2.2, 7.0)
        ));
        // Mild weight for decision consistency (steady methodical pace is still rewarded)
        table.put(FeatureExtractor.Feature.DECISION_CONSISTENCY, skillTable(
            counts(4.0, 3.5, 2.5),
            counts(2.5, 4.5, 3.0),
            counts(2.0, 3.5, 4.5)
        ));
        // Tempo keputusan: bobot halus agar bermain agak cepat tidak langsung melambungkan kesulitan
        table.put(FeatureExtractor.Feature.DECISION_PACE, skillTable(
            counts(3.8, 3.8, 2.4),
            counts(2.8, 4.4, 2.8),
            counts(2.0, 3.8, 4.2)
        ));
        // Slider precision: frequent slider misses smoothly ease difficulty without pressuring the player
        table.put(FeatureExtractor.Feature.SLIDER_PRECISION, skillTable(
            counts(6.5, 2.5, 1.0),
            counts(2.0, 5.5, 2.5),
            counts(0.7, 2.3, 7.0)
        ));
        // Decision quality: evaluates what choices the player makes in context
        table.put(FeatureExtractor.Feature.DECISION_QUALITY, skillTable(
            counts(6.0, 3.0, 1.0),
            counts(2.0, 5.5, 2.5),
            counts(0.8, 2.2, 7.0)
        ));
        return table;
    }

    private static Map<SkillLevel, Map<FeatureExtractor.Level, Double>> skillTable(
        Map<FeatureExtractor.Level, Double> beginner,
        Map<FeatureExtractor.Level, Double> intermediate,
        Map<FeatureExtractor.Level, Double> advanced
    ) {
        Map<SkillLevel, Map<FeatureExtractor.Level, Double>> map = new EnumMap<>(SkillLevel.class);
        map.put(SkillLevel.BEGINNER, beginner);
        map.put(SkillLevel.INTERMEDIATE, intermediate);
        map.put(SkillLevel.ADVANCED, advanced);
        return map;
    }

    private static Map<FeatureExtractor.Level, Double> counts(double low, double med, double high) {
        Map<FeatureExtractor.Level, Double> map = new EnumMap<>(FeatureExtractor.Level.class);
        map.put(FeatureExtractor.Level.LOW, low);
        map.put(FeatureExtractor.Level.MEDIUM, med);
        map.put(FeatureExtractor.Level.HIGH, high);
        return map;
    }
}
