package com.adaptiverpg.entities;

import java.util.Objects;

/**
 * Base combat entity representing shared RPG attributes and status flags.
 */
public abstract class Entity {

    private final String name;
    private int maxHp;
    private int hp;
    private int maxMp;
    private int mp;
    private int baseAttack;
    private int baseDefense;
    private int speed;
    private double critChance;
    private boolean defending;
    private double temporaryDamageReduction;

    protected Entity(
        String name,
        int maxHp,
        int maxMp,
        int baseAttack,
        int baseDefense,
        int speed,
        double critChance
    ) {
        this.name = Objects.requireNonNull(name, "Entity name must not be null");
        if (maxHp <= 0 || maxMp < 0 || baseAttack < 0 || baseDefense < 0 || speed < 0) {
            throw new IllegalArgumentException("Entity base stats must be valid positive/non-negative values.");
        }
        this.maxHp = maxHp;
        this.hp = maxHp;
        this.maxMp = maxMp;
        this.mp = maxMp;
        this.baseAttack = baseAttack;
        this.baseDefense = baseDefense;
        this.speed = speed;
        this.critChance = Math.max(0.0, Math.min(1.0, critChance));
    }

    public String getName() { return name; }
    public int getMaxHp() { return maxHp; }
    public int getHp() { return hp; }
    public int getMaxMp() { return maxMp; }
    public int getMp() { return mp; }
    public int getBaseAttack() { return baseAttack; }
    public int getBaseDefense() { return baseDefense; }
    public int getSpeed() { return speed; }
    public double getCritChance() { return critChance; }
    public boolean isDefending() { return defending; }
    public double getTemporaryDamageReduction() { return temporaryDamageReduction; }
    public boolean isAlive() { return hp > 0; }

    public int getEffectiveAttack() { return baseAttack; }
    public int getEffectiveDefense() { return baseDefense; }
    public double getEffectiveCritChance() { return critChance; }

    public int takeDamage(int rawDamage) {
        if (rawDamage <= 0 || !isAlive()) {
            return 0;
        }
        int actual = Math.min(hp, rawDamage);
        hp -= actual;
        return actual;
    }

    public int heal(int amount) {
        if (amount <= 0 || !isAlive()) {
            return 0;
        }
        int before = hp;
        hp = Math.min(getEffectiveMaxHp(), hp + amount);
        return hp - before;
    }

    public int restoreMp(int amount) {
        if (amount <= 0) {
            return 0;
        }
        int before = mp;
        mp = Math.min(maxMp, mp + amount);
        return mp - before;
    }

    public boolean spendMp(int cost) {
        if (cost < 0 || mp < cost) {
            return false;
        }
        mp -= cost;
        return true;
    }

    public int drainMp(int amount) {
        if (amount <= 0) {
            return 0;
        }
        int drained = Math.min(mp, amount);
        mp -= drained;
        return drained;
    }

    public int getEffectiveMaxHp() {
        return maxHp;
    }

    public void setDefending(boolean defending, double reduction) {
        this.defending = defending;
        this.temporaryDamageReduction = defending ? Math.max(0.0, Math.min(0.85, reduction)) : 0.0;
    }

    public void clearTurnDefense() {
        this.defending = false;
        this.temporaryDamageReduction = 0.0;
    }

    public void setHpDirectly(int value) {
        this.hp = Math.max(0, Math.min(getEffectiveMaxHp(), value));
    }

    public void setMpDirectly(int value) {
        this.mp = Math.max(0, Math.min(maxMp, value));
    }

    public void fullRestore() {
        this.hp = getEffectiveMaxHp();
        this.mp = maxMp;
        clearTurnDefense();
    }

    public double getHpRatio() {
        return (double) hp / Math.max(1, getEffectiveMaxHp());
    }

    public double getMpRatio() {
        return maxMp == 0 ? 1.0 : (double) mp / maxMp;
    }
}
