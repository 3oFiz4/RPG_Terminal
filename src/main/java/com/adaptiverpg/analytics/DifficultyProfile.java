package com.adaptiverpg.analytics;

import com.adaptiverpg.entities.Enemy;

/**
 * Multi-dimensional difficulty profile applied to enemies across 8 tiers (Noob .. Apollyon).
 * Scales tactical intelligence, aggression, damage, defense, and vitality at extreme tiers.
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

    public double getHpMultiplier() {
        double norm = Math.max(0.0, Math.min(1.0, (scalarLevel - 0.65) / (2.30 - 0.65)));
        return 0.85 + (norm * 0.95); // 0.85x at Noob .. 1.80x at Apollyon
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
