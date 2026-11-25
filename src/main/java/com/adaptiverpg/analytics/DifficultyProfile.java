package com.adaptiverpg.analytics;

import com.adaptiverpg.combat.CombatAction;
import com.adaptiverpg.combat.CombatActionType;
import com.adaptiverpg.entities.Enemy;

/**
 * Multi-dimensional difficulty profile applied to enemies and interactive combat timing
 * across 8 Bayesian tiers (Noob .. Apollyon).
 */
public record DifficultyProfile(
    double scalarLevel,
    double damageMultiplier,
    double defenseMultiplier,
    double aggression,
    double decisionQuality
) {
    public DifficultyTier getTier() {
        return DifficultyTier.fromScalar(scalarLevel);
    }

    public double getNormalizedDifficulty() {
        return Math.max(0.0, Math.min(1.0, (scalarLevel - 0.65) / (2.30 - 0.65)));
    }

    public double getHpMultiplier() {
        return 0.85 + (getNormalizedDifficulty() * 0.95); // 0.85x at Noob .. 1.80x at Apollyon
    }

    /**
     * Slider oscillation speed multiplier driven by Bayesian skill difficulty.
     * Noob (~0.75x) is calm; Apollyon (~2.65x) requires razor-sharp reflexes.
     */
    public double getAttackSliderSpeedMultiplier() {
        return 0.75 + (getNormalizedDifficulty() * 1.90);
    }

    /**
     * Number of sequential timing sliders spawned for an offensive attack.
     * Scales from 1 at Noob/Amateur up to 3-4 at Demonic/Apollyon.
     */
    public int getAttackSliderCount(CombatAction action, boolean isBoss) {
        int base;
        if (scalarLevel < 0.95) {
            base = 1;
        } else if (scalarLevel < 1.45) {
            base = 2;
        } else {
            base = 3;
        }
        boolean heavySkill = action != null
            && action.getType() == CombatActionType.ABILITY
            && ("power_strike".equals(action.getAbilityId()) || "fireball".equals(action.getAbilityId()));
        if ((heavySkill || isBoss) && scalarLevel >= 1.75) {
            base = Math.min(4, base + 1);
        }
        return base;
    }

    /**
     * Half-width (in normalized [0..1] bar space) of the Yellow Perfect zone for attack sliders.
     */
    public double getYellowZoneHalfWidth() {
        return 0.13 - (getNormalizedDifficulty() * 0.06); // 0.13 (26% bar) .. 0.07 (14% bar)
    }

    /**
     * Total single-sweep duration in milliseconds for the interactive Parry slider.
     * Tighter at higher Bayesian difficulties.
     */
    public long getParrySweepDurationMs() {
        return Math.round(920.0 - (getNormalizedDifficulty() * 520.0)); // 920ms .. 400ms
    }

    /**
     * Half-width (in normalized [0..1] bar space) of the Yellow Parry sweet spot.
     */
    public double getParryYellowHalfWidth() {
        return 0.16 - (getNormalizedDifficulty() * 0.085); // 0.16 .. 0.075
    }

    /**
     * Probability that the enemy reliably hits the Yellow bar on its own visible slider.
     * Increases smoothly from 0.15 (Noob) up to 0.95 (Apollyon).
     */
    public double getEnemySliderMastery() {
        return 0.15 + (getNormalizedDifficulty() * 0.80);
    }

    /**
     * Chance that an enemy attempts a visible Parry Reflex slider against an incoming strike.
     */
    public double getEnemyParryAttemptChance(boolean isBoss) {
        double base = 0.18 + (getNormalizedDifficulty() * 0.34) + (isBoss ? 0.08 : 0.0);
        return Math.min(0.62, base);
    }

    /**
     * Probability that an enemy's parry slider locks inside the Yellow bar when attempted.
     */
    public double getEnemyParrySuccessChance(boolean isBoss, boolean playerWasPerfect) {
        double mastery = 0.25 + (getNormalizedDifficulty() * 0.55) + (isBoss ? 0.06 : 0.0);
        if (playerWasPerfect) {
            mastery *= 0.50;
        }
        return Math.max(0.08, Math.min(0.85, mastery));
    }

    public long getEnemySliderSweepDurationMs() {
        return Math.round(760.0 - (getNormalizedDifficulty() * 320.0)); // 760ms .. 440ms
    }

    public void applyTo(Enemy enemy) {
        enemy.applyDifficultyModifiers(damageMultiplier, defenseMultiplier, aggression, decisionQuality, getHpMultiplier());
    }

    public static DifficultyProfile fromScalar(double scalar) {
        double clamped = Math.max(0.65, Math.min(2.30, scalar));
        double normalized = (clamped - 0.65) / (2.30 - 0.65);
        normalized = Math.max(0.0, Math.min(1.0, normalized));

        double dmgMult = 0.72 + (normalized * 1.13);     // 0.72x .. 1.85x
        double defMult = 0.75 + (normalized * 0.90);     // 0.75x .. 1.65x
        double aggression = 0.20 + (normalized * 0.78);  // 0.20 .. 0.98
        double quality = 0.15 + (normalized * 0.83);     // 0.15 .. 0.98
        return new DifficultyProfile(clamped, dmgMult, defMult, aggression, quality);
    }
}
