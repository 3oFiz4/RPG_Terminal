package com.adaptiverpg.inventory;

/**
 * Equippable weapon providing attack power and optional critical hit bonus.
 */
public final class Weapon extends Item {

    private final int attackBonus;
    private final double critBonus;

    public Weapon(String id, String name, String description, int attackBonus, double critBonus) {
        super(id, name, description, false);
        if (attackBonus < 0 || critBonus < 0.0 || critBonus > 0.5) {
            throw new IllegalArgumentException("Invalid weapon stat bonuses.");
        }
        this.attackBonus = attackBonus;
        this.critBonus = critBonus;
    }

    public int getAttackBonus() { return attackBonus; }
    public double getCritBonus() { return critBonus; }

    public static Weapon basicSword() {
        return new Weapon("basic_sword", "Basic Sword", "Reliable iron blade (+6 ATK, +3% CRIT).", 6, 0.03);
    }

    public static Weapon steelBlade() {
        return new Weapon("steel_blade", "Steel Blade", "Tempered edge (+10 ATK, +6% CRIT).", 10, 0.06);
    }
}
