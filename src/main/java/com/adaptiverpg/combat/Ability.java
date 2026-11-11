package com.adaptiverpg.combat;

import java.util.Objects;

/**
 * Defines a special combat ability with explicit costs, target rules, and cooldown.
 */
public final class Ability {

    public enum EffectType {
        PHYSICAL_DAMAGE,
        MAGICAL_DAMAGE,
        DEFENSIVE_SHIELD,
        PRIORITY_STRIKE
    }

    public enum TargetType {
        ENEMY,
        SELF
    }

    private final String id;
    private final String name;
    private final String description;
    private final int mpCost;
    private final double powerMultiplier;
    private final int flatBonus;
    private final EffectType effectType;
    private final TargetType targetType;
    private final int cooldownTurns;
    private int remainingCooldown;

    public Ability(
        String id,
        String name,
        String description,
        int mpCost,
        double powerMultiplier,
        int flatBonus,
        EffectType effectType,
        TargetType targetType,
        int cooldownTurns
    ) {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name);
        this.description = Objects.requireNonNull(description);
        if (mpCost < 0 || cooldownTurns < 0) {
            throw new IllegalArgumentException("MP cost and cooldown must be non-negative.");
        }
        this.mpCost = mpCost;
        this.powerMultiplier = powerMultiplier;
        this.flatBonus = flatBonus;
        this.effectType = Objects.requireNonNull(effectType);
        this.targetType = Objects.requireNonNull(targetType);
        this.cooldownTurns = cooldownTurns;
        this.remainingCooldown = 0;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public int getMpCost() { return mpCost; }
    public double getPowerMultiplier() { return powerMultiplier; }
    public int getFlatBonus() { return flatBonus; }
    public EffectType getEffectType() { return effectType; }
    public TargetType getTargetType() { return targetType; }
    public int getCooldownTurns() { return cooldownTurns; }
    public int getRemainingCooldown() { return remainingCooldown; }

    public boolean isReady() {
        return remainingCooldown == 0;
    }

    public void triggerCooldown() {
        this.remainingCooldown = cooldownTurns;
    }

    public void tickCooldown() {
        if (remainingCooldown > 0) {
            remainingCooldown--;
        }
    }

    public void resetCooldown() {
        this.remainingCooldown = 0;
    }

    public Ability copy() {
        return new Ability(id, name, description, mpCost, powerMultiplier, flatBonus, effectType, targetType, cooldownTurns);
    }
}
