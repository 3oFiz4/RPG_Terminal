package com.adaptiverpg.inventory;

/**
 * Equippable armor providing defense and optional max HP bonus.
 */
public final class Armor extends Item {

    private final int defenseBonus;
    private final int maxHpBonus;

    public Armor(String id, String name, String description, int defenseBonus, int maxHpBonus) {
        super(id, name, description, false);
        if (defenseBonus < 0 || maxHpBonus < 0) {
            throw new IllegalArgumentException("Armor bonuses must be non-negative.");
        }
        this.defenseBonus = defenseBonus;
        this.maxHpBonus = maxHpBonus;
    }

    public int getDefenseBonus() { return defenseBonus; }
    public int getMaxHpBonus() { return maxHpBonus; }

    public static Armor ironArmor() {
        return new Armor("iron_armor", "Iron Armor", "Sturdy plate (+5 DEF, +15 Max HP).", 5, 15);
    }

    public static Armor knightPlate() {
        return new Armor("knight_plate", "Knight Plate", "Heavy forged armor (+9 DEF, +25 Max HP).", 9, 25);
    }
}
