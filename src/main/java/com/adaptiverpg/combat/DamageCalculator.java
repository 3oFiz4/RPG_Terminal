package com.adaptiverpg.combat;

import com.adaptiverpg.entities.Entity;

import java.util.Objects;
import java.util.Random;

/**
 * Pure combat damage calculation engine with injectable Random for deterministic testing.
 */
public final class DamageCalculator {

    public record DamageOutcome(int damage, boolean critical, boolean mitigatedByDefense) {}

    private final Random random;

    public DamageCalculator() {
        this(new Random());
    }

    public DamageCalculator(Random random) {
        this.random = Objects.requireNonNull(random);
    }

    public DamageOutcome calculate(
        Entity attacker,
        Entity defender,
        double powerMultiplier,
        int flatBonus,
        double extraCritChance,
        boolean pierceHalfDefense,
        boolean bypassGuard
    ) {
        Objects.requireNonNull(attacker);
        Objects.requireNonNull(defender);

        double base = (attacker.getEffectiveAttack() * powerMultiplier) + flatBonus;
        double effectiveDefense = defender.getEffectiveDefense();
        if (pierceHalfDefense) {
            effectiveDefense *= 0.5;
        }
        if (bypassGuard) {
            effectiveDefense *= 0.35;
        }

        double mitigated = Math.max(1.0, base - (effectiveDefense * 0.65));

        double critProb = Math.max(0.0, Math.min(0.95, attacker.getEffectiveCritChance() + extraCritChance));
        boolean isCrit = random.nextDouble() < critProb;
        if (isCrit) {
            mitigated *= 1.5;
        }

        // Small +/- 8% variance for organic RPG feel
        double variance = 0.92 + (random.nextDouble() * 0.16);
        mitigated *= variance;

        boolean guardMitigated = false;
        if (defender.isDefending() && !bypassGuard) {
            mitigated *= (1.0 - defender.getTemporaryDamageReduction());
            guardMitigated = true;
        }

        int finalDamage = Math.max(1, (int) Math.round(mitigated));
        return new DamageOutcome(finalDamage, isCrit, guardMitigated);
    }
}
