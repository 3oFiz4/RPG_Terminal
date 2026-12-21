package com.adaptiverpg.analytics;

import com.adaptiverpg.combat.CombatActionType;
import com.adaptiverpg.engine.GameConfig;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class BayesianEstimatorTest {

    @Test
    void priorInitializationMatchesConfiguredDistribution() {
        GameConfig config = new GameConfig.Builder().priors(0.50, 0.35, 0.15).build();
        BayesianEstimator estimator = new BayesianEstimator(config);
        PlayerSkillModel model = estimator.getCurrentModel();

        assertEquals(0.50, model.probabilityOf(SkillLevel.BEGINNER), 1e-6);
        assertEquals(0.35, model.probabilityOf(SkillLevel.INTERMEDIATE), 1e-6);
        assertEquals(0.15, model.probabilityOf(SkillLevel.ADVANCED), 1e-6);
        assertEquals(0, model.getObservationUpdates());
    }

    @Test
    void posteriorShiftsTowardAdvancedOnStrongEvidenceAndNormalizesToOne() {
        BayesianEstimator estimator = new BayesianEstimator(GameConfig.defaults());
        Map<FeatureExtractor.Feature, Optional<FeatureExtractor.Level>> strong = new EnumMap<>(FeatureExtractor.Feature.class);
        strong.put(FeatureExtractor.Feature.DAMAGE_EFFICIENCY, Optional.of(FeatureExtractor.Level.HIGH));
        strong.put(FeatureExtractor.Feature.RESOURCE_EFFICIENCY, Optional.of(FeatureExtractor.Level.HIGH));
        strong.put(FeatureExtractor.Feature.TACTICAL_ADAPTATION, Optional.of(FeatureExtractor.Level.HIGH));
        strong.put(FeatureExtractor.Feature.SURVIVAL_OUTCOME, Optional.of(FeatureExtractor.Level.HIGH));
        strong.put(FeatureExtractor.Feature.DECISION_CONSISTENCY, Optional.of(FeatureExtractor.Level.HIGH));

        for (int i = 0; i < 4; i++) {
            assertTrue(estimator.updateFromFeatures(strong));
        }

        PlayerSkillModel model = estimator.getCurrentModel();
        double sum = model.probabilityOf(SkillLevel.BEGINNER)
            + model.probabilityOf(SkillLevel.INTERMEDIATE)
            + model.probabilityOf(SkillLevel.ADVANCED);

        assertEquals(1.0, sum, 1e-9);
        assertEquals(SkillLevel.ADVANCED, model.getMostLikelySkill());
        assertTrue(model.getConfidence() > 0.60);
    }

    @Test
    void missingObservationsAreSkippedCleanly() {
        BayesianEstimator estimator = new BayesianEstimator(GameConfig.defaults());
        Map<FeatureExtractor.Feature, Optional<FeatureExtractor.Level>> partial = new EnumMap<>(FeatureExtractor.Feature.class);
        partial.put(FeatureExtractor.Feature.DAMAGE_EFFICIENCY, Optional.of(FeatureExtractor.Level.HIGH));
        partial.put(FeatureExtractor.Feature.RESOURCE_EFFICIENCY, Optional.of(FeatureExtractor.Level.HIGH));
        partial.put(FeatureExtractor.Feature.SURVIVAL_OUTCOME, Optional.of(FeatureExtractor.Level.HIGH));
        partial.put(FeatureExtractor.Feature.TACTICAL_ADAPTATION, Optional.empty());
        partial.put(FeatureExtractor.Feature.DECISION_CONSISTENCY, Optional.empty());

        assertTrue(estimator.updateFromFeatures(partial));
        PlayerSkillModel model = estimator.getCurrentModel();
        assertEquals(1, model.getObservationUpdates());
        assertFalse(Double.isNaN(model.probabilityOf(SkillLevel.ADVANCED)));
    }

    @Test
    void insufficientEvidenceDoesNotUpdatePosterior() {
        BayesianEstimator estimator = new BayesianEstimator(GameConfig.defaults());
        PlayerSkillModel before = estimator.getCurrentModel();

        // Only 2 features present (below minimum threshold of 3)
        Map<FeatureExtractor.Feature, Optional<FeatureExtractor.Level>> sparse = new EnumMap<>(FeatureExtractor.Feature.class);
        sparse.put(FeatureExtractor.Feature.DAMAGE_EFFICIENCY, Optional.of(FeatureExtractor.Level.HIGH));
        sparse.put(FeatureExtractor.Feature.SURVIVAL_OUTCOME, Optional.of(FeatureExtractor.Level.HIGH));

        assertFalse(estimator.updateFromFeatures(sparse));
        assertEquals(before.probabilityOf(SkillLevel.BEGINNER),
            estimator.getCurrentModel().probabilityOf(SkillLevel.BEGINNER), 1e-9);
        assertEquals(0, estimator.getCurrentModel().getObservationUpdates());
    }

    @Test
    void numericalStabilityAcrossManySequentialUpdates() {
        BayesianEstimator estimator = new BayesianEstimator(GameConfig.defaults());
        Map<FeatureExtractor.Feature, Optional<FeatureExtractor.Level>> weak = new EnumMap<>(FeatureExtractor.Feature.class);
        weak.put(FeatureExtractor.Feature.DAMAGE_EFFICIENCY, Optional.of(FeatureExtractor.Level.LOW));
        weak.put(FeatureExtractor.Feature.RESOURCE_EFFICIENCY, Optional.of(FeatureExtractor.Level.LOW));
        weak.put(FeatureExtractor.Feature.TACTICAL_ADAPTATION, Optional.of(FeatureExtractor.Level.LOW));
        weak.put(FeatureExtractor.Feature.SURVIVAL_OUTCOME, Optional.of(FeatureExtractor.Level.LOW));

        for (int i = 0; i < 200; i++) {
            assertTrue(estimator.updateFromFeatures(weak));
        }

        PlayerSkillModel model = estimator.getCurrentModel();
        for (SkillLevel level : SkillLevel.values()) {
            double p = model.probabilityOf(level);
            assertFalse(Double.isNaN(p));
            assertFalse(Double.isInfinite(p));
            assertTrue(p > 0.0, "Floor should keep posterior adaptable without underflow.");
        }
    }

    @Test
    void slowMethodicalPlayerIsNotPenalizedByReactionTime() {
        EncounterTelemetry slowSteady = new EncounterTelemetry("goblin");
        for (int i = 0; i < 4; i++) {
            slowSteady.recordActionableReactionMs(6000L + (i * 100L)); // ~6s methodical pace
            slowSteady.recordTurn(CombatActionType.ABILITY, 25, 4, false, false, false, true, false, true, true, true, true);
        }
        slowSteady.finish(true, false, 0.85, 0.65);

        FeatureExtractor extractor = new FeatureExtractor();
        Map<FeatureExtractor.Feature, Optional<FeatureExtractor.Level>> features = extractor.extract(slowSteady);
        assertEquals(Optional.of(FeatureExtractor.Level.HIGH), features.get(FeatureExtractor.Feature.DECISION_CONSISTENCY));
    }

    @Test
    void fastDecisivePlayerScoresHighDecisionPaceAndReachesApollyonTier() {
        EncounterTelemetry fastMastery = new EncounterTelemetry("orc");
        for (int i = 0; i < 4; i++) {
            fastMastery.recordActionableReactionMs(750L + (i * 50L));
            fastMastery.recordTurn(CombatActionType.ABILITY, 32, 3, true, false, false, true, false, true, true, true, true);
        }
        fastMastery.finish(true, false, 0.90, 0.80);

        FeatureExtractor extractor = new FeatureExtractor();
        Map<FeatureExtractor.Feature, Optional<FeatureExtractor.Level>> features = extractor.extract(fastMastery);
        assertEquals(Optional.of(FeatureExtractor.Level.HIGH), features.get(FeatureExtractor.Feature.DECISION_PACE));

        assertEquals(DifficultyTier.NOOB, DifficultyTier.fromScalar(0.65));
        assertEquals(DifficultyTier.AMATEUR, DifficultyTier.fromScalar(0.85));
        assertEquals(DifficultyTier.SKILLED, DifficultyTier.fromScalar(1.00));
        assertEquals(DifficultyTier.PRO, DifficultyTier.fromScalar(1.25));
        assertEquals(DifficultyTier.ADVANCED, DifficultyTier.fromScalar(1.50));
        assertEquals(DifficultyTier.EXTREME, DifficultyTier.fromScalar(1.75));
        assertEquals(DifficultyTier.DEMONIC, DifficultyTier.fromScalar(2.00));
        assertEquals(DifficultyTier.APOLLYON, DifficultyTier.fromScalar(2.30));
    }

    @Test
    void tracksSliderMissRateAndDecisionQualityWithoutPressuringStrugglingPlayers() {
        EncounterTelemetry struggling = new EncounterTelemetry("goblin");
        for (int i = 0; i < 4; i++) {
            struggling.recordActionableReactionMs(4200L);
            struggling.recordTurn(CombatActionType.ITEM, 0, 12, false, false, false, false, true, true, false, true, false);
            struggling.recordDecisionContext(CombatActionType.ITEM, true, true, 0.96);
            struggling.recordSliderOutcome(0, 3);
        }
        struggling.finish(false, false, 0.0, 0.50);

        FeatureExtractor extractor = new FeatureExtractor();
        Map<FeatureExtractor.Feature, Optional<FeatureExtractor.Level>> features = extractor.extract(struggling);
        assertEquals(Optional.of(FeatureExtractor.Level.LOW), features.get(FeatureExtractor.Feature.SLIDER_PRECISION));
        assertEquals(Optional.of(FeatureExtractor.Level.LOW), features.get(FeatureExtractor.Feature.DECISION_QUALITY));

        BayesianEstimator estimator = new BayesianEstimator(GameConfig.defaults());
        assertTrue(estimator.updateFromEncounter(struggling));
        assertEquals(SkillLevel.BEGINNER, estimator.getCurrentModel().getMostLikelySkill());
    }

    @Test
    void fastButAveragePlayerDoesNotSpikeDifficultyPrematurely() {
        EncounterTelemetry fastAverage = new EncounterTelemetry("goblin");
        for (int i = 0; i < 4; i++) {
            fastAverage.recordActionableReactionMs(950L); // Bermain cepat (< 1 detik)
            fastAverage.recordTurn(CombatActionType.ATTACK, 14, 10, false, false, false, false, false, false, false, false, false);
            fastAverage.recordDecisionContext(CombatActionType.ATTACK, false, false, 0.70);
            fastAverage.recordSliderOutcome(1, 2); // Akurasi biasa saja (50%)
        }
        fastAverage.finish(true, false, 0.55, 0.70);

        FeatureExtractor extractor = new FeatureExtractor();
        Map<FeatureExtractor.Feature, Optional<FeatureExtractor.Level>> features = extractor.extract(fastAverage);
        assertNotEquals(Optional.of(FeatureExtractor.Level.HIGH), features.get(FeatureExtractor.Feature.DECISION_PACE),
            "Klik cepat dengan performa rata-rata tidak boleh dianggap tempo mahir (HIGH).");

        BayesianEstimator estimator = new BayesianEstimator(GameConfig.defaults());
        DifficultyController controller = new DifficultyController(GameConfig.defaults());
        for (int i = 0; i < 2; i++) {
            estimator.updateFromEncounter(fastAverage);
            controller.update(estimator.getCurrentModel(), true, 0.55);
        }
        assertTrue(controller.getCurrentScalar() < 1.35,
            "2 pertarungan cepat biasa tidak boleh langsung melonjak ke tingkat Pro/Extreme/Apollyon.");
    }
}
