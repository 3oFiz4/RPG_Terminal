package com.adaptiverpg.inventory;

import java.util.Optional;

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

    public static Armor obsidianMail() {
        return new Armor("obsidian_mail", "Obsidian Mail", "Tartarus dark armor (+14 DEF, +45 Max HP).", 14, 45);
    }

    public static Armor minotaurAegis() {
        return new Armor("minotaur_aegis", "Minotaur Aegis", "Labyrinth warplate (+20 DEF, +70 Max HP).", 20, 70);
    }

    public static Optional<Armor> byId(String id) {
        if (id == null) return Optional.empty();
        return switch (id) {
            case "iron_armor" -> Optional.of(ironArmor());
            case "knight_plate" -> Optional.of(knightPlate());
            case "obsidian_mail" -> Optional.of(obsidianMail());
            case "minotaur_aegis" -> Optional.of(minotaurAegis());
            default -> Optional.empty();
        };
    }
}
