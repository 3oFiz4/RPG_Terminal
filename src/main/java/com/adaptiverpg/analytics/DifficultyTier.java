package com.adaptiverpg.analytics;

/**
 * Eight progressive difficulty tiers from Noob to Apollyon.
 */
public enum DifficultyTier {
    NOOB("Noob", 0.65),
    AMATEUR("Amateur", 0.85),
    SKILLED("Skilled", 1.00),
    PRO("Pro", 1.25),
    ADVANCED("Advanced", 1.50),
    EXTREME("Extreme", 1.75),
    DEMONIC("Demonic", 2.00),
    APOLLYON("Apollyon", 2.30);

    private final String displayName;
    private final double targetScalar;

    DifficultyTier(String displayName, double targetScalar) {
        this.displayName = displayName;
        this.targetScalar = targetScalar;
    }

    public String getDisplayName() { return displayName; }
    public double getTargetScalar() { return targetScalar; }

    public static DifficultyTier fromScalar(double scalar) {
        if (scalar < 0.75) return NOOB;
        if (scalar < 0.95) return AMATEUR;
        if (scalar < 1.12) return SKILLED;
        if (scalar < 1.38) return PRO;
        if (scalar < 1.62) return ADVANCED;
        if (scalar < 1.88) return EXTREME;
        if (scalar < 2.15) return DEMONIC;
        return APOLLYON;
    }
}
