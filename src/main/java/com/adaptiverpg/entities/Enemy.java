package com.adaptiverpg.entities;

import com.adaptiverpg.ai.EnemyDecisionPolicy;
import com.adaptiverpg.ai.EnemyIntent;
import com.adaptiverpg.ai.PlayerTendencyTracker;
import com.adaptiverpg.renderer.Element;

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

    // Adaptive difficulty modifiers applied per encounter
    private double damageMultiplier = 1.0;
    private double defenseMultiplier = 1.0;
    private double aggression = 0.5;
    private double decisionQuality = 0.5;
    private double hpMultiplier = 1.0;
    private final boolean boss;
    private final String title;
    private double stageAttack = 1.0;
    private double stageHp = 1.0;
    private String stageName;
    private Element element = Element.NEUTRAL;

    public Element getElement() { return element; }
    public void setElement(Element element) { this.element = element == null ? Element.NEUTRAL : element; }

    /** Makes enemies tougher the deeper the stage (0-based). */
    public void scaleForStage(int stage) {
        this.stageAttack = 1.30 + 0.16 * stage;
        this.stageHp = 1.45 + 0.30 * stage;
        setHpDirectly(getEffectiveMaxHp());
    }

    public void rename(String name) { this.stageName = name; }

    @Override
    public String getName() { return stageName != null ? stageName : super.getName(); }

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
        this(archetypeId, name, spriteId, maxHp, maxMp, baseAttack, baseDefense, speed, critChance,
            xpReward, goldReward, decisionPolicy, false, "");
    }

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
        EnemyDecisionPolicy decisionPolicy,
        boolean boss,
        String title
    ) {
        super(name, maxHp, maxMp, baseAttack, baseDefense, speed, critChance);
        this.archetypeId = Objects.requireNonNull(archetypeId);
        this.spriteId = Objects.requireNonNull(spriteId);
        this.xpReward = Math.max(0, xpReward);
        this.goldReward = Math.max(0, goldReward);
        this.decisionPolicy = Objects.requireNonNull(decisionPolicy);
        this.boss = boss;
        this.title = title == null ? "" : title;
    }

    public String getArchetypeId() { return archetypeId; }
    public String getSpriteId() { return spriteId; }
    public int getXpReward() { return xpReward; }
    public int getGoldReward() { return goldReward; }
    public EnemyDecisionPolicy getDecisionPolicy() { return decisionPolicy; }
    public boolean isBoss() { return boss; }
    public String getTitle() { return title; }

    public void applyDifficultyModifiers(
        double damageMultiplier,
        double defenseMultiplier,
        double aggression,
        double decisionQuality
    ) {
        applyDifficultyModifiers(damageMultiplier, defenseMultiplier, aggression, decisionQuality, 1.0);
    }

    public void applyDifficultyModifiers(
        double damageMultiplier,
        double defenseMultiplier,
        double aggression,
        double decisionQuality,
        double hpMultiplier
    ) {
        this.damageMultiplier = Math.max(0.5, Math.min(2.5, damageMultiplier));
        this.defenseMultiplier = Math.max(0.5, Math.min(2.5, defenseMultiplier));
        this.aggression = Math.max(0.0, Math.min(1.0, aggression));
        this.decisionQuality = Math.max(0.0, Math.min(1.0, decisionQuality));
        boolean fullHealth = getHp() == getMaxHp();
        this.hpMultiplier = Math.max(0.7, Math.min(2.2, hpMultiplier));
        if (fullHealth) {
            setHpDirectly(getEffectiveMaxHp());
        }
    }

    @Override
    public int getEffectiveMaxHp() {
        return Math.max(1, (int) Math.round(getMaxHp() * hpMultiplier * stageHp));
    }

    public double getDamageMultiplier() { return damageMultiplier; }
    public double getDefenseMultiplier() { return defenseMultiplier; }
    public double getAggression() { return aggression; }
    public double getDecisionQuality() { return decisionQuality; }

    @Override
    public int getEffectiveAttack() {
        return Math.max(1, (int) Math.round(getBaseAttack() * damageMultiplier * stageAttack));
    }

    @Override
    public int getEffectiveDefense() {
        return applyDefenseStatusModifier((int) Math.round(getBaseDefense() * defenseMultiplier));
    }

    public EnemyIntent chooseIntent(Player target, PlayerTendencyTracker tendencies, Random random) {
        return decisionPolicy.decide(this, target, tendencies, aggression, decisionQuality, random);
    }
}
