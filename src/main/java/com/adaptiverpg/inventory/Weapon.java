package com.adaptiverpg.inventory;

import java.util.Optional;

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

    public static Weapon runicGreatsword() {
        return new Weapon("runic_greatsword", "Runic Greatsword", "Etched warblade (+15 ATK, +10% CRIT).", 15, 0.10);
    }

    public static Weapon aegisSpear() {
        return new Weapon("aegis_spear", "Aegis Spear", "Olympian lance (+20 ATK, +12% CRIT).", 20, 0.12);
    }

    public static Weapon mythrilFang() {
        return new Weapon("mythril_fang", "Mythril Fang", "Mythic labyrinth edge (+26 ATK, +18% CRIT).", 26, 0.18);
    }

    public static Optional<Weapon> byId(String id) {
        if (id == null) return Optional.empty();
        return switch (id) {
            case "basic_sword" -> Optional.of(basicSword());
            case "steel_blade" -> Optional.of(steelBlade());
            case "runic_greatsword" -> Optional.of(runicGreatsword());
            case "aegis_spear" -> Optional.of(aegisSpear());
            case "mythril_fang" -> Optional.of(mythrilFang());
            default -> Optional.empty();
        };
    }
}
