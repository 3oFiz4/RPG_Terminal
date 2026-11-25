package com.adaptiverpg.analytics;

import com.adaptiverpg.combat.CombatAction;
import com.adaptiverpg.engine.GameConfig;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DifficultyControllerTest {

    @Test
    void doesNotAdaptBeforeMinimumEncounterThreshold() {
        GameConfig config = new GameConfig.Builder().minEncountersBeforeAdaptation(3).build();
        DifficultyController controller = new DifficultyController(config);
        double baseline = controller.getCurrentScalar();

        PlayerSkillModel highSkillEarly = new PlayerSkillModel(
            Map.of(SkillLevel.BEGINNER, 0.05, SkillLevel.INTERMEDIATE, 0.15, SkillLevel.ADVANCED, 0.80),
            2
        );
        controller.update(highSkillEarly);
        assertEquals(baseline, controller.getCurrentScalar(), 1e-9);
    }

    @Test
    void enforcesGradualChangesAndRespectsBoundaries() {
        GameConfig config = new GameConfig.Builder()
            .minEncountersBeforeAdaptation(1)
            .difficultyBounds(0.70, 1.45)
            .maxStepPerEncounter(0.08)
            .build();
        DifficultyController controller = new DifficultyController(config);

        PlayerSkillModel expert = new PlayerSkillModel(
            Map.of(SkillLevel.BEGINNER, 0.01, SkillLevel.INTERMEDIATE, 0.04, SkillLevel.ADVANCED, 0.95),
            5
        );

        double prev = controller.getCurrentScalar();
        for (int i = 0; i < 20; i++) {
            controller.update(expert);
            double curr = controller.getCurrentScalar();
            assertTrue(curr - prev <= 0.080001, "Single update must not exceed maxStepPerEncounter.");
            assertTrue(curr >= 0.70 && curr <= 1.45, "Difficulty must remain within bounds.");
            prev = curr;
        }
        assertTrue(controller.getCurrentScalar() > 1.25);
    }

    @Test
    void preventsExcessiveOscillationWithHysteresis() {
        GameConfig config = new GameConfig.Builder()
            .minEncountersBeforeAdaptation(1)
            .hysteresisBand(0.06)
            .maxStepPerEncounter(0.08)
            .build();
        DifficultyController controller = new DifficultyController(config);

        PlayerSkillModel slightlyAbove = new PlayerSkillModel(
            Map.of(SkillLevel.BEGINNER, 0.25, SkillLevel.INTERMEDIATE, 0.45, SkillLevel.ADVANCED, 0.30),
            4
        );
        PlayerSkillModel slightlyBelow = new PlayerSkillModel(
            Map.of(SkillLevel.BEGINNER, 0.32, SkillLevel.INTERMEDIATE, 0.46, SkillLevel.ADVANCED, 0.22),
            5
        );

        double start = controller.getCurrentScalar();
        controller.update(slightlyAbove);
        double afterUp = controller.getCurrentScalar();
        controller.update(slightlyBelow);
        double afterDown = controller.getCurrentScalar();

        assertTrue(Math.abs(afterUp - afterDown) <= 0.08, "Hysteresis should suppress noisy jitter.");
        assertEquals(start, afterDown, 0.08);
    }

    @Test
    void fixedDifficultyModeIgnoresSkillUpdates() {
        GameConfig config = new GameConfig.Builder()
            .difficultyMode(GameConfig.DifficultyMode.FIXED_HARD)
            .build();
        DifficultyController controller = new DifficultyController(config);
        double fixed = controller.getCurrentScalar();

        PlayerSkillModel beginner = new PlayerSkillModel(
            Map.of(SkillLevel.BEGINNER, 0.95, SkillLevel.INTERMEDIATE, 0.04, SkillLevel.ADVANCED, 0.01),
            10
        );
        controller.update(beginner);
        assertEquals(fixed, controller.getCurrentScalar(), 1e-9);
    }

    @Test
    void bayesianDifficultyScalesMultiStageSlidersAndParryTightness() {
        DifficultyProfile noob = DifficultyProfile.fromScalar(0.65);
        DifficultyProfile skilled = DifficultyProfile.fromScalar(1.00);
        DifficultyProfile apollyon = DifficultyProfile.fromScalar(2.30);

        assertTrue(noob.getAttackSliderSpeedMultiplier() < skilled.getAttackSliderSpeedMultiplier());
        assertTrue(skilled.getAttackSliderSpeedMultiplier() < apollyon.getAttackSliderSpeedMultiplier());

        CombatAction attack = CombatAction.attack();
        CombatAction fireball = CombatAction.ability("fireball");
        assertEquals(1, noob.getAttackSliderCount(attack, false));
        assertEquals(2, skilled.getAttackSliderCount(attack, false));
        assertTrue(apollyon.getAttackSliderCount(fireball, true) >= 3);

        assertTrue(noob.getYellowZoneHalfWidth() > apollyon.getYellowZoneHalfWidth());
        assertTrue(noob.getParrySweepDurationMs() > apollyon.getParrySweepDurationMs());
        assertTrue(noob.getParryYellowHalfWidth() > apollyon.getParryYellowHalfWidth());
        assertTrue(noob.getEnemySliderMastery() < skilled.getEnemySliderMastery());
        assertTrue(skilled.getEnemySliderMastery() < apollyon.getEnemySliderMastery());
        assertTrue(noob.getEnemyParryAttemptChance(false) < apollyon.getEnemyParryAttemptChance(true));
        assertTrue(apollyon.getEnemyParrySuccessChance(true, true) < apollyon.getEnemyParrySuccessChance(true, false));
    }

    @Test
    void defeatRelievesDifficultyPressureInsteadOfEscalating() {
        GameConfig config = new GameConfig.Builder().minEncountersBeforeAdaptation(1).build();
        DifficultyController controller = new DifficultyController(config);
        controller.restoreScalar(1.50);

        PlayerSkillModel high = new PlayerSkillModel(
            Map.of(SkillLevel.BEGINNER, 0.05, SkillLevel.INTERMEDIATE, 0.15, SkillLevel.ADVANCED, 0.80),
            5
        );
        controller.update(high, false, 0.0);
        assertTrue(controller.getCurrentScalar() < 1.50, "Defeat should relieve difficulty pressure.");
    }
}
