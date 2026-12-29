package com.adaptiverpg.entities;

import com.adaptiverpg.combat.StatusEffect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * Base combat entity representing shared RPG attributes and status flags.
 */
public abstract class Entity {

    public record StatusState(int turnsRemaining, int stacks) {}

    public record StatusTickOutcome(int totalDamage, boolean skipTurn, boolean slowed, List<String> logs) {}

    private String name;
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
    private final Map<StatusEffect, StatusState> statuses = new EnumMap<>(StatusEffect.class);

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

    public void setName(String name) {
        if (name != null && !name.isBlank()) {
            this.name = name.trim();
        }
    }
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
    public int getEffectiveDefense() { return applyDefenseStatusModifier(baseDefense); }
    public double getEffectiveCritChance() { return critChance; }

    protected int applyDefenseStatusModifier(int rawDefense) {
        if (hasStatus(StatusEffect.VOID)) {
            return Math.max(0, (int) Math.round(rawDefense * 0.65));
        }
        return Math.max(0, rawDefense);
    }

    public boolean applyStatus(StatusEffect effect) {
        return effect != null && applyStatus(effect, effect.getDefaultDuration());
    }

    public boolean applyStatus(StatusEffect effect, int turns) {
        if (effect == null || turns <= 0 || !isAlive()) {
            return false;
        }
        StatusState existing = statuses.get(effect);
        if (existing == null) {
            statuses.put(effect, new StatusState(turns, 1));
        } else {
            int nextStacks = Math.min(effect.getMaxStacks(), existing.stacks() + 1);
            int nextTurns = Math.max(existing.turnsRemaining(), turns);
            statuses.put(effect, new StatusState(nextTurns, nextStacks));
        }
        return true;
    }

    public boolean hasStatus(StatusEffect effect) {
        return effect != null && statuses.containsKey(effect);
    }

    public int getStatusStacks(StatusEffect effect) {
        StatusState st = statuses.get(effect);
        return st == null ? 0 : st.stacks();
    }

    public int getStatusTurns(StatusEffect effect) {
        StatusState st = statuses.get(effect);
        return st == null ? 0 : st.turnsRemaining();
    }

    public Map<StatusEffect, StatusState> getActiveStatuses() {
        return Collections.unmodifiableMap(statuses);
    }

    public void removeStatus(StatusEffect effect) {
        statuses.remove(effect);
    }

    public void clearStatusEffects() {
        statuses.clear();
    }

    /**
     * Memproses efek status pada awal giliran entitas (Bakar, Racun, Beku, Kejut, Hampa).
     */
    public StatusTickOutcome tickStatusEffects(Random random) {
        if (statuses.isEmpty() || !isAlive()) {
            return new StatusTickOutcome(0, false, false, List.of());
        }
        List<String> logs = new ArrayList<>();
        int totalDamage = 0;
        boolean skipTurn = false;
        boolean slowed = false;
        List<StatusEffect> expired = new ArrayList<>();

        StatusState burn = statuses.get(StatusEffect.BURN);
        if (burn != null && isAlive()) {
            int dmg = Math.max(4, (int) Math.round(getEffectiveMaxHp() * 0.06));
            int dealt = takeDamage(dmg);
            totalDamage += dealt;
            logs.add(String.format("%s menderita %d kerusakan dari efek BAKAR!", getName(), dealt));
        }

        StatusState poison = statuses.get(StatusEffect.POISON);
        if (poison != null && isAlive()) {
            int perStack = Math.max(3, (int) Math.round(getEffectiveMaxHp() * 0.04));
            int dealt = takeDamage(perStack * poison.stacks());
            totalDamage += dealt;
            logs.add(String.format("%s terkena %d kerusakan RACUN (x%d)!", getName(), dealt, poison.stacks()));
        }

        StatusState freeze = statuses.get(StatusEffect.FREEZE);
        if (freeze != null && isAlive()) {
            skipTurn = true;
            slowed = true;
            logs.add(String.format("%s MEMBEKU dan melewatkan gilirannya!", getName()));
        }

        StatusState shock = statuses.get(StatusEffect.SHOCK);
        if (shock != null && isAlive() && !skipTurn) {
            slowed = true;
            if (random != null && random.nextDouble() < 0.35) {
                skipTurn = true;
                logs.add(String.format("%s lumpuh oleh efek KEJUT dan gagal menyerang!", getName()));
            } else {
                logs.add(String.format("%s terganggu oleh efek KEJUT (tangkisan melemah)!", getName()));
            }
        }

        for (Map.Entry<StatusEffect, StatusState> entry : new ArrayList<>(statuses.entrySet())) {
            int left = entry.getValue().turnsRemaining() - 1;
            if (left <= 0) {
                expired.add(entry.getKey());
            } else {
                statuses.put(entry.getKey(), new StatusState(left, entry.getValue().stacks()));
            }
        }
        for (StatusEffect eff : expired) {
            statuses.remove(eff);
            if (isAlive()) {
                logs.add(String.format("Efek %s pada %s telah berakhir.", eff.getBadge(), getName()));
            }
        }
        return new StatusTickOutcome(totalDamage, skipTurn, slowed, logs);
    }

    public String formatStatusBadges() {
        if (statuses.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<StatusEffect, StatusState> e : statuses.entrySet()) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append('[').append(e.getKey().getBadge());
            if (e.getValue().stacks() > 1) {
                sb.append(" x").append(e.getValue().stacks());
            }
            sb.append(' ').append(e.getValue().turnsRemaining()).append("t]");
        }
        return sb.toString();
    }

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
