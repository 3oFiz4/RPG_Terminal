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

    public static List<Ability> starterAbilities() {
        return List.of(powerStrike(), fireball(), shield(), quickStrike());
    }
}
