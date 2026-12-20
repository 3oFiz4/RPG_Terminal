package com.adaptiverpg.inventory;

import java.util.Optional;

/**
 * Consumable potion restoring HP and/or MP.
 */
public final class Potion extends Item {

    private final int hpRestore;
    private final int mpRestore;

    public Potion(String id, String name, String description, int hpRestore, int mpRestore) {
        super(id, name, description, true);
        if (hpRestore < 0 || mpRestore < 0 || (hpRestore == 0 && mpRestore == 0)) {
            throw new IllegalArgumentException("Potion must restore a positive amount of HP or MP.");
        }
        this.hpRestore = hpRestore;
        this.mpRestore = mpRestore;
    }

    public int getHpRestore() { return hpRestore; }
    public int getMpRestore() { return mpRestore; }

    public static Potion healthPotion() {
        return new Potion("health_potion", "Health Potion", "Restores 35 HP.", 35, 0);
    }

    public static Potion greaterHealthPotion() {
        return new Potion("greater_health_potion", "Greater HP Potion", "Restores 80 HP.", 80, 0);
    }

    public static Potion manaPotion() {
        return new Potion("mana_potion", "Mana Potion", "Restores 25 MP.", 0, 25);
    }

    public static Potion elixirOfClarity() {
        return new Potion("elixir_of_clarity", "Elixir of Clarity", "Restores 60 HP & 40 MP.", 60, 40);
    }

    public static Potion heroicDraught() {
        return new Potion("heroic_draught", "Heroic Draught", "Restores 120 HP & 60 MP.", 120, 60);
    }

    public static Potion magicPower() {
        return new Potion("magic_power", "Magic Power", "+50 MP, ATK +10 sampai 1 pertarungan selesai.", 0, 50);
    }

    public static Optional<Potion> byId(String id) {
        if (id == null) return Optional.empty();
        return switch (id) {
            case "health_potion" -> Optional.of(healthPotion());
            case "greater_health_potion" -> Optional.of(greaterHealthPotion());
            case "mana_potion" -> Optional.of(manaPotion());
            case "elixir_of_clarity" -> Optional.of(elixirOfClarity());
            case "magic_power" -> Optional.of(magicPower());
            case "heroic_draught" -> Optional.of(heroicDraught());
            default -> Optional.empty();
        };
    }
}
