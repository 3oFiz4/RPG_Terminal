package com.adaptiverpg.combat;

import java.util.List;

/**
 * Standard catalog of player abilities.
 */
public final class AbilityCatalog {

    private AbilityCatalog() {}

    public static Ability powerStrike() {
        return new Ability(
            "power_strike",
            "Power Strike",
            "Heavy physical blow dealing 1.65x ATK damage.",
            8,
            1.65,
            4,
            Ability.EffectType.PHYSICAL_DAMAGE,
            Ability.TargetType.ENEMY,
            1
        );
    }

    public static Ability fireball() {
        return new Ability(
            "fireball",
            "Fireball",
            "Arcane fire blast piercing half of enemy defense.",
            14,
            1.80,
            8,
            Ability.EffectType.MAGICAL_DAMAGE,
            Ability.TargetType.ENEMY,
            2
        );
    }

    public static Ability shield() {
        return new Ability(
            "shield",
            "Shield",
            "Raises a barrier reducing incoming damage by 60% this turn.",
            6,
            0.60,
            0,
            Ability.EffectType.DEFENSIVE_SHIELD,
            Ability.TargetType.SELF,
            1
        );
    }

    public static Ability quickStrike() {
        return new Ability(
            "quick_strike",
            "Quick Strike",
            "Swift low-cost attack (0.85x ATK) with boosted critical chance.",
            4,
            0.85,
            2,
            Ability.EffectType.PRIORITY_STRIKE,
            Ability.TargetType.ENEMY,
            0
        );
    }

    private static Ability bossSkill(String id, String name, int mp, double power, int bonus, int cooldown) {
        return new Ability(id, name, "Jurus warisan bos.", mp, power, bonus,
            Ability.EffectType.MAGICAL_DAMAGE, Ability.TargetType.ENEMY, cooldown);
    }

    public static Ability dragonSlash() { return bossSkill("dragon_slash", "Tebasan Api", 18, 2.3, 12, 2); }

    public static Ability iceStorm() { return bossSkill("ice_storm", "Badai Es", 22, 2.7, 16, 3); }

    public static Ability meteor() { return bossSkill("meteor", "Meteor Dewa", 30, 3.4, 30, 4); }

    public static Ability venomBurst() { return bossSkill("venom_burst", "Ledakan Racun", 24, 3.6, 34, 3); }

    public static Ability shadowReaper() { return bossSkill("shadow_reaper", "Sabit Maut", 26, 3.8, 38, 3); }

    public static Ability crystalRain() { return bossSkill("crystal_rain", "Hujan Kristal", 28, 4.0, 42, 3); }

    public static Ability thunderStrike() { return bossSkill("thunder_strike", "Petir Langit", 30, 4.3, 48, 3); }

    public static Ability voidNova() { return bossSkill("void_nova", "Nova Hampa", 34, 4.8, 56, 3); }

    public static java.util.Optional<Ability> bossSkillById(String id) {
        return java.util.stream.Stream.of(dragonSlash(), iceStorm(), meteor(), venomBurst(), shadowReaper(), crystalRain(), thunderStrike(), voidNova())
            .filter(a -> a.getId().equals(id)).findFirst();
    }

    public static List<Ability> starterAbilities() {
        return List.of(powerStrike(), fireball(), shield(), quickStrike());
    }
}
