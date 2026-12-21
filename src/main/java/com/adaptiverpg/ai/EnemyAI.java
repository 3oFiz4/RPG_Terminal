package com.adaptiverpg.ai;

import com.adaptiverpg.combat.CombatActionType;
import com.adaptiverpg.entities.Enemy;
import com.adaptiverpg.entities.Player;

import java.util.Random;

/**
 * Concrete enemy decision policies providing distinct archetype behaviors
 * and tactical counterplay against observed player tendencies.
 */
public final class EnemyAI {

    private EnemyAI() {}

    /**
     * Goblin: fast, aggressive, opportunistic; disrupts frequent ability users
     * and punishes predictable play.
     */
    public static final class GoblinPolicy implements EnemyDecisionPolicy {
        @Override
        public EnemyIntent decide(
            Enemy self,
            Player target,
            PlayerTendencyTracker tendencies,
            double aggression,
            double decisionQuality,
            Random random
        ) {
            boolean smartMove = random.nextDouble() < decisionQuality;

            if (smartMove && tendencies.getWindowCount() >= 2) {
                if (tendencies.recentRatio(CombatActionType.ABILITY) >= 0.50 && target.getMp() >= 6) {
                    return EnemyIntent.INTERRUPT;
                }
                if (tendencies.getConsecutiveDefends() >= 2) {
                    return EnemyIntent.GUARD_BREAK;
                }
                if (tendencies.isPredictable()) {
                    return EnemyIntent.AGGRESSIVE_STRIKE;
                }
            }

            double roll = random.nextDouble();
            double aggressiveThreshold = 0.45 + (0.35 * aggression);
            if (roll < aggressiveThreshold) {
                return EnemyIntent.AGGRESSIVE_STRIKE;
            }
            if (self.getHpRatio() < 0.30 && roll > 0.85) {
                return EnemyIntent.DEFEND;
            }
            return EnemyIntent.BASIC_ATTACK;
        }
    }

    /**
     * Orc: slow, durable, hard-hitting; breaks turtles with Guard Break
     * and unleashes Heavy Cleave when confident.
     */
    public static final class OrcPolicy implements EnemyDecisionPolicy {
        @Override
        public EnemyIntent decide(
            Enemy self,
            Player target,
            PlayerTendencyTracker tendencies,
            double aggression,
            double decisionQuality,
            Random random
        ) {
            boolean smartMove = random.nextDouble() < decisionQuality;

            if (smartMove && tendencies.getWindowCount() >= 2) {
                if (tendencies.getConsecutiveDefends() >= 1 || tendencies.recentRatio(CombatActionType.DEFEND) >= 0.40) {
                    return EnemyIntent.GUARD_BREAK;
                }
                if (tendencies.recentRatio(CombatActionType.ATTACK) >= 0.65 && self.getHpRatio() < 0.55) {
                    return EnemyIntent.DEFEND;
                }
            }

            double roll = random.nextDouble();
            if (roll < 0.35 + (0.35 * aggression)) {
                return EnemyIntent.HEAVY_CLEAVE;
            }
            if (roll < 0.50 && self.getHpRatio() < 0.40) {
                return EnemyIntent.DEFEND;
            }
            return EnemyIntent.BASIC_ATTACK;
        }
    }

    /**
     * Skeleton: balanced and defensive; raises Bone Shield against heavy physical
     * attackers and uses Interrupt against ability spam.
     */
    public static final class SkeletonPolicy implements EnemyDecisionPolicy {
        @Override
        public EnemyIntent decide(
            Enemy self,
            Player target,
            PlayerTendencyTracker tendencies,
            double aggression,
            double decisionQuality,
            Random random
        ) {
            boolean smartMove = random.nextDouble() < decisionQuality;

            if (smartMove && tendencies.getWindowCount() >= 2) {
                if (tendencies.recentRatio(CombatActionType.ATTACK) >= 0.60 && !self.isDefending()) {
                    return EnemyIntent.BONE_SHIELD;
                }
                if (tendencies.recentRatio(CombatActionType.ABILITY) >= 0.50) {
                    return EnemyIntent.INTERRUPT;
                }
                if (tendencies.getConsecutiveDefends() >= 2) {
                    return EnemyIntent.GUARD_BREAK;
                }
            }

            double roll = random.nextDouble();
            double defendChance = Math.max(0.20, 0.50 - (0.25 * aggression));
            if (roll < defendChance) {
                return EnemyIntent.BONE_SHIELD;
            }
            if (roll < defendChance + 0.25) {
                return EnemyIntent.INTERRUPT;
            }
            return EnemyIntent.BASIC_ATTACK;
        }
    }

    /**
     * Configurable tactical policy for Mythical Bosses, adapting rapidly to player patterns.
     */
    public static final class MythicBossPolicy implements EnemyDecisionPolicy {
        private final boolean prefersMagicDisrupt;
        private final boolean prefersGuardCrush;
        private final boolean favorsShieldOnLowHp;

        public MythicBossPolicy(boolean prefersMagicDisrupt, boolean prefersGuardCrush, boolean favorsShieldOnLowHp) {
            this.prefersMagicDisrupt = prefersMagicDisrupt;
            this.prefersGuardCrush = prefersGuardCrush;
            this.favorsShieldOnLowHp = favorsShieldOnLowHp;
        }

        @Override
        public EnemyIntent decide(
            Enemy self,
            Player target,
            PlayerTendencyTracker tendencies,
            double aggression,
            double decisionQuality,
            Random random
        ) {
            boolean smartMove = random.nextDouble() < Math.max(0.45, decisionQuality);

            // Fase 2 Adaptif: bos secara aktif menangkal pola Fase 1 pemain
            if (self.isPhaseTwo() && self.getPhaseStance() != null) {
                double stanceRoll = random.nextDouble();
                switch (self.getPhaseStance()) {
                    case GUARD_CRUSHER -> {
                        if (stanceRoll < 0.72) {
                            return EnemyIntent.GUARD_BREAK;
                        }
                    }
                    case ARCANE_DISRUPT -> {
                        if (stanceRoll < 0.70 && target.getMp() >= 4) {
                            return EnemyIntent.INTERRUPT;
                        }
                    }
                    case COUNTER_STRIKE -> {
                        if (!self.isDefending() && stanceRoll < 0.48) {
                            return EnemyIntent.BONE_SHIELD;
                        }
                        if (stanceRoll < 0.85) {
                            return EnemyIntent.AGGRESSIVE_STRIKE;
                        }
                    }
                    case BLOOD_PRESSURE -> {
                        if (stanceRoll < 0.60) {
                            return EnemyIntent.HEAVY_CLEAVE;
                        }
                        return EnemyIntent.AGGRESSIVE_STRIKE;
                    }
                }
            }

            if (smartMove && tendencies.getWindowCount() >= 1) {
                if (tendencies.getConsecutiveDefends() >= 1 || (prefersGuardCrush && tendencies.recentRatio(CombatActionType.DEFEND) >= 0.30)) {
                    return EnemyIntent.GUARD_BREAK;
                }
                if (tendencies.recentRatio(CombatActionType.ABILITY) >= 0.45 && (prefersMagicDisrupt || target.getMp() >= 8)) {
                    return EnemyIntent.INTERRUPT;
                }
                if (favorsShieldOnLowHp && self.getHpRatio() < 0.45 && !self.isDefending() && tendencies.recentRatio(CombatActionType.ATTACK) >= 0.50) {
                    return EnemyIntent.BONE_SHIELD;
                }
            }

            double roll = random.nextDouble();
            if (roll < 0.40 + (0.35 * aggression)) {
                return EnemyIntent.HEAVY_CLEAVE;
            }
            if (roll < 0.78) {
                return EnemyIntent.AGGRESSIVE_STRIKE;
            }
            return favorsShieldOnLowHp ? EnemyIntent.DEFEND : EnemyIntent.INTERRUPT;
        }
    }
}
