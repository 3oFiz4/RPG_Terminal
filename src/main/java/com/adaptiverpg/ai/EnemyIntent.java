package com.adaptiverpg.ai;

/**
 * Tactical action chosen by an enemy AI policy for its turn.
 */
public enum EnemyIntent {
    BASIC_ATTACK("Basic Attack", 1.0, false, false),
    AGGRESSIVE_STRIKE("Frenzied Strike", 1.35, false, false),
    DEFEND("Defensive Stance", 0.0, false, false),
    GUARD_BREAK("Guard Breaker", 1.15, true, false),
    INTERRUPT("Disrupting Blow", 1.10, false, true),
    HEAVY_CLEAVE("Heavy Cleave", 1.50, false, false),
    BONE_SHIELD("Bone Shield", 0.0, false, false);

    private final String displayName;
    private final double damageMultiplier;
    private final boolean bypassesDefense;
    private final boolean drainsMp;

    EnemyIntent(String displayName, double damageMultiplier, boolean bypassesDefense, boolean drainsMp) {
        this.displayName = displayName;
        this.damageMultiplier = damageMultiplier;
        this.bypassesDefense = bypassesDefense;
        this.drainsMp = drainsMp;
    }

    public String getDisplayName() { return displayName; }
    public double getDamageMultiplier() { return damageMultiplier; }
    public boolean bypassesDefense() { return bypassesDefense; }
    public boolean drainsMp() { return drainsMp; }
    public boolean isDefensive() { return this == DEFEND || this == BONE_SHIELD; }
}
