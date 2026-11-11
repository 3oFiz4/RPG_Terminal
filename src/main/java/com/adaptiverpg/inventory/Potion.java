package com.adaptiverpg.inventory;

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

    public static Potion manaPotion() {
        return new Potion("mana_potion", "Mana Potion", "Restores 25 MP.", 0, 25);
    }
}
