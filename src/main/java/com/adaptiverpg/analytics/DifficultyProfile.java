package com.adaptiverpg.analytics;

import com.adaptiverpg.entities.Enemy;

/**
 * Multi-dimensional difficulty profile applied to enemies.
 * Adjusts tactical intelligence, aggression, damage, and defense rather than merely inflating HP.
 */
public record DifficultyProfile(
    double scalarLevel,
    double damageMultiplier,
    double defenseMultiplier,
    double aggression,
    double decisionQuality
) {
    public void applyTo(Enemy enemy) {
        enemy.applyDifficultyModifiers(damageMultiplier, defenseMultiplier, aggression, decisionQuality);
    }

    public static DifficultyProfile fromScalar(double scalar) {
        double clamped = Math.max(0.65, Math.min(1.50, scalar));
        double normalized = (clamped - 0.70) / (1.45 - 0.70);
        normalized = Math.max(0.0, Math.min(1.0, normalized));

        double dmgMult = 0.78 + (normalized * 0.52);     // 0.78x .. 1.30x
        double defMult = 0.80 + (normalized * 0.45);     // 0.80x .. 1.25x
        double aggression = 0.25 + (normalized * 0.65);  // 0.25 .. 0.90
        double quality = 0.20 + (normalized * 0.75);     // 0.20 .. 0.95
        return new DifficultyProfile(clamped, dmgMult, defMult, aggression, quality);
    }
}
