package com.adaptiverpg.entities;

import java.util.Random;

/** Companions hatched from shop eggs. The order matches the sprites in PetArt. */
public enum Pet {
    NAGA_ES("Naga Es", "LEGENDARIS", 6, 16, 3, 2),
    NAGA_API("Naga Api", "LEGENDARIS", 6, 20, 0, 0),
    PHOENIX("Phoenix", "EPIK", 12, 11, 8, 2),
    HARIMAU_PETIR("Harimau Petir", "EPIK", 18, 13, 0, 0),
    SERIGALA_BAYANGAN("Serigala Bayangan", "LANGKA", 29, 8, 0, 0),
    KOBRA_IBLIS("Kobra Iblis", "LANGKA", 29, 7, 0, 3);

    public static final int EGG_PRICE = 80;

    private final String title;
    private final String rarity;
    private final int weight;
    private final int damage;
    private final int heal;
    private final int mana;

    Pet(String title, String rarity, int weight, int damage, int heal, int mana) {
        this.title = title;
        this.rarity = rarity;
        this.weight = weight;
        this.damage = damage;
        this.heal = heal;
        this.mana = mana;
    }

    public String getTitle() { return title; }
    public String getRarity() { return rarity; }
    public int getChance() { return weight; }
    public int getDamage() { return damage; }
    public int getHeal() { return heal; }
    public int getMana() { return mana; }

    public static Pet hatch(Random random) {
        int roll = random.nextInt(100);
        for (Pet pet : values()) {
            roll -= pet.weight;
            if (roll < 0) {
                return pet;
            }
        }
        return KOBRA_IBLIS;
    }
}
