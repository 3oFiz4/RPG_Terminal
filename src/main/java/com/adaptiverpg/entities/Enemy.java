package com.adaptiverpg.entities;

import com.adaptiverpg.ai.EnemyDecisionPolicy;
import com.adaptiverpg.ai.EnemyIntent;
import com.adaptiverpg.ai.PlayerTendencyTracker;

import java.util.Objects;
import java.util.Random;

/**
 * Extensible base class for all RPG enemies.
 * Adding new enemy types does not require modifying CombatEngine.
 */
public abstract class Enemy extends Entity {

    private final String archetypeId;
    private final String spriteId;
    private final int xpReward;
    private final int goldReward;
    private final EnemyDecisionPolicy decisionPolicy;

    // Adaptive difficulty modifiers applied per encounter (never merely inflating HP)
    private double damageMultiplier = 1.0;
    private double defenseMultiplier = 1.0;
    private double aggression = 0.5;
    private double decisionQuality = 0.5;

    protected Enemy(
        String archetypeId,
        String name,
        String spriteId,
        int maxHp,
        int maxMp,
        int baseAttack,
        int baseDefense,
        int speed,
        double critChance,
        int xpReward,
        int goldReward,
        EnemyDecisionPolicy decisionPolicy
    ) {
        super(name, maxHp, maxMp, baseAttack, baseDefense, speed, critChance);
        this.archetypeId = Objects.requireNonNull(archetypeId);
        this.spriteId = Objects.requireNonNull(spriteId);
        this.xpReward = Math.max(0, xpReward);
        this.goldReward = Math.max(0, goldReward);
        this.decisionPolicy = Objects.requireNonNull(decisionPolicy);
    }

    public String getArchetypeId() { return archetypeId; }
    public String getSpriteId() { return spriteId; }
    public int getXpReward() { return xpReward; }
    public int getGoldReward() { return goldReward; }
    public EnemyDecisionPolicy getDecisionPolicy() { return decisionPolicy; }

    public void applyDifficultyModifiers(
        double damageMultiplier,
        double defenseMultiplier,
        double aggression,
        double decisionQuality
    ) {
        this.damageMultiplier = Math.max(0.5, Math.min(2.0, damageMultiplier));
        this.defenseMultiplier = Math.max(0.5, Math.min(2.0, defenseMultiplier));
        this.aggression = Math.max(0.0, Math.min(1.0, aggression));
        this.decisionQuality = Math.max(0.0, Math.min(1.0, decisionQuality));
    }

    public double getDamageMultiplier() { return damageMultiplier; }
    public double getDefenseMultiplier() { return defenseMultiplier; }
    public double getAggression() { return aggression; }
    public double getDecisionQuality() { return decisionQuality; }

    @Override
    public int getEffectiveAttack() {
        return Math.max(1, (int) Math.round(getBaseAttack() * damageMultiplier));
    }

    @Override
    public int getEffectiveDefense() {
        return Math.max(0, (int) Math.round(getBaseDefense() * defenseMultiplier));
    }

    public EnemyIntent chooseIntent(Player target, PlayerTendencyTracker tendencies, Random random) {
        return decisionPolicy.decide(this, target, tendencies, aggression, decisionQuality, random);
    }
}
