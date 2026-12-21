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

    public static Weapon sandScimitar() {
        return new Weapon("sand_scimitar", "Pedang Gurun", "Bilah lengkung (+9 ATK, +8% CRIT).", 9, 0.08);
    }

    public static Weapon frostAxe() {
        return new Weapon("frost_axe", "Kapak Es", "Kapak beku (+14 ATK, +9% CRIT).", 14, 0.09);
    }

    public static Weapon flameKatana() {
        return new Weapon("flame_katana", "Katana Api", "Katana membara (+22 ATK, +15% CRIT).", 22, 0.15);
    }

    public static Weapon dragonBlade() {
        return new Weapon("dragon_blade", "Pedang Naga Api", "Senjata bos (+24 ATK, +20% CRIT).", 24, 0.20);
    }

    public static Weapon frostSpear() {
        return new Weapon("frost_spear", "Tombak Naga Es", "Senjata bos (+29 ATK, +22% CRIT).", 29, 0.22);
    }

    public static Weapon godSword() {
        return new Weapon("god_sword", "Pedang Dewa", "Senjata bos (+38 ATK, +30% CRIT).", 38, 0.30);
    }

    public static Weapon venomFang() {
        return new Weapon("venom_fang", "Taring Racun", "Senjata bos (+42 ATK, +30% CRIT).", 42, 0.30);
    }

    public static Weapon shadowScythe() {
        return new Weapon("shadow_scythe", "Sabit Bayangan", "Senjata bos (+46 ATK, +30% CRIT).", 46, 0.30);
    }

    public static Weapon crystalLance() {
        return new Weapon("crystal_lance", "Tombak Kristal", "Senjata bos (+50 ATK, +30% CRIT).", 50, 0.30);
    }

    public static Weapon stormBlade() {
        return new Weapon("storm_blade", "Pedang Petir", "Senjata bos (+55 ATK, +30% CRIT).", 55, 0.30);
    }

    public static Weapon voidEdge() {
        return new Weapon("void_edge", "Bilah Hampa", "Senjata bos (+62 ATK, +30% CRIT).", 62, 0.30);
    }

    public static Weapon katana() {
        return new Weapon("katana", "Katana", "Tebasan ganda (+18 ATK, +14% CRIT).", 18, 0.14);
    }

    public static Weapon elfBow() {
        return new Weapon("elf_bow", "Busur Elf", "Panah jitu (+16 ATK, +16% CRIT).", 16, 0.16);
    }

    public static Weapon warHammer() {
        return new Weapon("war_hammer", "Palu Raksasa", "Hantaman berat (+21 ATK, +6% CRIT).", 21, 0.06);
    }

    public static Weapon shadowDagger() {
        return new Weapon("shadow_dagger", "Belati Bayangan", "Tusukan cepat (+13 ATK, +20% CRIT).", 13, 0.20);
    }

    public static Weapon keris() {
        return new Weapon("keris", "Keris Sakti", "Keris berluk (+19 ATK, +18% CRIT).", 19, 0.18);
    }

    public static Weapon kujang() {
        return new Weapon("kujang", "Kujang Pusaka", "Pusaka Sunda (+17 ATK, +17% CRIT).", 17, 0.17);
    }

    public static Weapon trident() {
        return new Weapon("trident", "Trisula Laut", "Tiga mata tombak (+23 ATK, +10% CRIT).", 23, 0.10);
    }

    public static Weapon magicStaff() {
        return new Weapon("magic_staff", "Tongkat Sihir", "Ledakan sihir (+18 ATK, +15% CRIT).", 18, 0.15);
    }

    public static Weapon dragonClaw() {
        return new Weapon("dragon_claw", "Cakar Naga", "Cakaran beruntun (+20 ATK, +19% CRIT).", 20, 0.19);
    }

    public static Weapon ironMace() {
        return new Weapon("iron_mace", "Gada Rujakpolo", "Gada berduri (+22 ATK, +7% CRIT).", 22, 0.07);
    }

    public static Weapon iceKatana() {
        return new Weapon("ice_katana", "Katana Es", "Katana beku (+21 ATK, +15% CRIT).", 21, 0.15);
    }

    public static Weapon thunderKatana() {
        return new Weapon("thunder_katana", "Katana Petir", "Katana menyambar (+24 ATK, +16% CRIT).", 24, 0.16);
    }

    public static Weapon fireBow() {
        return new Weapon("fire_bow", "Busur Api", "Panah membara (+20 ATK, +17% CRIT).", 20, 0.17);
    }

    public static Weapon thunderAxe() {
        return new Weapon("thunder_axe", "Kapak Petir", "Kapak halilintar (+23 ATK, +9% CRIT).", 23, 0.09);
    }

    public static Weapon frostHammer() {
        return new Weapon("frost_hammer", "Palu Es", "Palu pembeku (+24 ATK, +7% CRIT).", 24, 0.07);
    }

    public static Weapon poisonScythe() {
        return new Weapon("poison_scythe", "Sabit Racun", "Sabit beracun (+22 ATK, +14% CRIT).", 22, 0.14);
    }

    /** Semua senjata yang bisa didapat dari peti harta. */
    public static java.util.List<Weapon> chestPool() {
        return new java.util.ArrayList<>(java.util.List.of(katana(), sandScimitar(), frostAxe(), elfBow(), warHammer(),
            shadowDagger(), flameKatana(), steelBlade(), runicGreatsword(), aegisSpear(),
            keris(), kujang(), trident(), magicStaff(), dragonClaw(),
            ironMace(), iceKatana(), thunderKatana(), fireBow(), thunderAxe(),
            frostHammer(), poisonScythe()));
    }

    /** Seluruh katalog senjata di dalam game (awal, peti, dan jarahan bos) untuk Kodeks Koleksi. */
    public static java.util.List<Weapon> allCatalogWeapons() {
        java.util.List<Weapon> all = new java.util.ArrayList<>();
        all.add(basicSword());
        all.addAll(chestPool());
        all.add(mythrilFang());
        all.add(dragonBlade());
        all.add(frostSpear());
        all.add(godSword());
        all.add(venomFang());
        all.add(shadowScythe());
        all.add(crystalLance());
        all.add(stormBlade());
        all.add(voidEdge());
        return java.util.Collections.unmodifiableList(all);
    }

    public static Optional<Weapon> byId(String id) {
        if (id == null) return Optional.empty();
        return switch (id) {
            case "katana" -> Optional.of(katana());
            case "elf_bow" -> Optional.of(elfBow());
            case "war_hammer" -> Optional.of(warHammer());
            case "shadow_dagger" -> Optional.of(shadowDagger());
            case "keris" -> Optional.of(keris());
            case "kujang" -> Optional.of(kujang());
            case "trident" -> Optional.of(trident());
            case "magic_staff" -> Optional.of(magicStaff());
            case "dragon_claw" -> Optional.of(dragonClaw());
            case "iron_mace" -> Optional.of(ironMace());
            case "ice_katana" -> Optional.of(iceKatana());
            case "thunder_katana" -> Optional.of(thunderKatana());
            case "fire_bow" -> Optional.of(fireBow());
            case "thunder_axe" -> Optional.of(thunderAxe());
            case "frost_hammer" -> Optional.of(frostHammer());
            case "poison_scythe" -> Optional.of(poisonScythe());
            case "basic_sword" -> Optional.of(basicSword());
            case "steel_blade" -> Optional.of(steelBlade());
            case "runic_greatsword" -> Optional.of(runicGreatsword());
            case "aegis_spear" -> Optional.of(aegisSpear());
            case "sand_scimitar" -> Optional.of(sandScimitar());
            case "frost_axe" -> Optional.of(frostAxe());
            case "flame_katana" -> Optional.of(flameKatana());
            case "dragon_blade" -> Optional.of(dragonBlade());
            case "frost_spear" -> Optional.of(frostSpear());
            case "god_sword" -> Optional.of(godSword());
            case "venom_fang" -> Optional.of(venomFang());
            case "shadow_scythe" -> Optional.of(shadowScythe());
            case "crystal_lance" -> Optional.of(crystalLance());
            case "storm_blade" -> Optional.of(stormBlade());
            case "void_edge" -> Optional.of(voidEdge());
            case "mythril_fang" -> Optional.of(mythrilFang());
            default -> Optional.empty();
        };
    }
}
