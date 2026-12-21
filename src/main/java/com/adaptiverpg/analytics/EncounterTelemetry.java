package com.adaptiverpg.analytics;

import com.adaptiverpg.combat.CombatActionType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Raw gameplay observations collected during a single combat encounter.
 * Strictly separates raw measurements from Bayesian skill inference.
 */
public final class EncounterTelemetry {

    /** Reaction times below 120ms likely reflect accidental key repeat; above 15s reflect idle/reading. */
    public static final long MIN_VALID_REACTION_MS = 120L;
    public static final long MAX_VALID_REACTION_MS = 15_000L;

    private final String enemyArchetype;
    private final List<Long> validReactionTimesMs = new ArrayList<>();
    private final Map<CombatActionType, Integer> actionCounts = new EnumMap<>(CombatActionType.class);

    private int totalTurns;
    private int totalDamageDealt;
    private int totalDamageReceived;
    private int criticalHits;
    private int defenseAttempts;
    private int defenseSuccesses;
    private int abilityUses;
    private int effectiveAbilityUses;
    private int counterplayOpportunities;
    private int counterplaySuccesses;
    private int repeatedIneffectiveActions;
    private int enemyTacticShifts;
    private int adaptationsAfterShift;
    private int sliderAttempts;
    private int sliderHits;
    private int parryAttempts;
    private int parrySuccesses;
    private int smartDecisions;
    private int decisionEvaluations;

    private boolean completed;
    private boolean victory;
    private boolean fled;
    private double remainingHpRatio;
    private double remainingMpRatio;

    public EncounterTelemetry(String enemyArchetype) {
        this.enemyArchetype = enemyArchetype == null ? "unknown" : enemyArchetype;
    }

    /**
     * Records reaction latency ONLY from an actionable combat prompt to decision confirmation.
     * Excludes menu browsing, dialogue reading, and idle periods outside [120ms, 15000ms].
     */
    public void recordActionableReactionMs(long elapsedMs) {
        if (elapsedMs >= MIN_VALID_REACTION_MS && elapsedMs <= MAX_VALID_REACTION_MS) {
            validReactionTimesMs.add(elapsedMs);
        }
    }

    public void recordTurn(
        CombatActionType actionType,
        int damageDealt,
        int damageReceived,
        boolean criticalHit,
        boolean defenseAttempted,
        boolean defenseSucceeded,
        boolean abilityEffective,
        boolean ineffectiveAction,
        boolean counterplayOpportunity,
        boolean counterplaySucceeded,
        boolean enemyShiftedTactics,
        boolean playerAdaptedToShift
    ) {
        totalTurns++;
        if (actionType != null) {
            actionCounts.merge(actionType, 1, Integer::sum);
        }
        totalDamageDealt += Math.max(0, damageDealt);
        totalDamageReceived += Math.max(0, damageReceived);
        if (criticalHit) {
            criticalHits++;
        }
        if (defenseAttempted) {
            defenseAttempts++;
            if (defenseSucceeded) {
                defenseSuccesses++;
            }
        }
        if (actionType == CombatActionType.ABILITY) {
            abilityUses++;
            if (abilityEffective) {
                effectiveAbilityUses++;
            }
        }
        if (ineffectiveAction) {
            repeatedIneffectiveActions++;
        }
        if (counterplayOpportunity) {
            counterplayOpportunities++;
            if (counterplaySucceeded) {
                counterplaySuccesses++;
            }
        }
        if (enemyShiftedTactics) {
            enemyTacticShifts++;
            if (playerAdaptedToShift) {
                adaptationsAfterShift++;
            }
        }
    }

    /**
     * Records interactive slider accuracy (how often the player hits vs misses the Yellow bar).
     */
    public void recordSliderOutcome(int hits, int totalStages) {
        if (totalStages <= 0) {
            return;
        }
        int clampedHits = Math.max(0, Math.min(totalStages, hits));
        this.sliderAttempts += totalStages;
        this.sliderHits += clampedHits;
    }

    /**
     * Mencatat hasil percobaan parry interaktif pemain.
     */
    public void recordParryOutcome(boolean succeeded) {
        this.parryAttempts++;
        if (succeeded) {
            this.parrySuccesses++;
        }
    }

    /**
     * Records contextual decision quality: what the player chose given current HP, enemy guard, and outcome.
     */
    public void recordDecisionContext(
        CombatActionType actionType,
        boolean ineffective,
        boolean enemyWasDefending,
        double playerHpRatio
    ) {
        if (actionType == null || actionType == CombatActionType.FLEE) {
            return;
        }
        decisionEvaluations++;
        boolean poorHeal = actionType == CombatActionType.ITEM && playerHpRatio > 0.90;
        boolean smartGuard = (actionType == CombatActionType.DEFEND || actionType == CombatActionType.ABILITY) && playerHpRatio < 0.55;
        boolean smartBreak = actionType == CombatActionType.ABILITY && enemyWasDefending;
        boolean solidPlay = !ineffective && !poorHeal && (smartGuard || smartBreak || !enemyWasDefending);
        if (solidPlay) {
            smartDecisions++;
        }
    }

    public void finish(boolean victory, boolean fled, double remainingHpRatio, double remainingMpRatio) {
        this.completed = true;
        this.victory = victory;
        this.fled = fled;
        this.remainingHpRatio = Math.max(0.0, Math.min(1.0, remainingHpRatio));
        this.remainingMpRatio = Math.max(0.0, Math.min(1.0, remainingMpRatio));
    }

    public String getEnemyArchetype() { return enemyArchetype; }
    public List<Long> getValidReactionTimesMs() { return Collections.unmodifiableList(validReactionTimesMs); }
    public Map<CombatActionType, Integer> getActionCounts() { return Collections.unmodifiableMap(actionCounts); }
    public int getTotalTurns() { return totalTurns; }
    public int getTotalDamageDealt() { return totalDamageDealt; }
    public int getTotalDamageReceived() { return totalDamageReceived; }
    public int getCriticalHits() { return criticalHits; }
    public int getDefenseAttempts() { return defenseAttempts; }
    public int getDefenseSuccesses() { return defenseSuccesses; }
    public int getAbilityUses() { return abilityUses; }
    public int getEffectiveAbilityUses() { return effectiveAbilityUses; }
    public int getCounterplayOpportunities() { return counterplayOpportunities; }
    public int getCounterplaySuccesses() { return counterplaySuccesses; }
    public int getRepeatedIneffectiveActions() { return repeatedIneffectiveActions; }
    public int getEnemyTacticShifts() { return enemyTacticShifts; }
    public int getAdaptationsAfterShift() { return adaptationsAfterShift; }
    public boolean isCompleted() { return completed; }
    public boolean isVictory() { return victory; }
    public boolean isFled() { return fled; }
    public double getRemainingHpRatio() { return remainingHpRatio; }
    public double getRemainingMpRatio() { return remainingMpRatio; }

    public double getDamageEfficiency() {
        return (double) totalDamageDealt / Math.max(1.0, totalDamageReceived + 10.0);
    }

    public double getDefenseSuccessRate() {
        return defenseAttempts == 0 ? Double.NaN : (double) defenseSuccesses / defenseAttempts;
    }

    public double getAbilityEffectivenessRate() {
        return abilityUses == 0 ? Double.NaN : (double) effectiveAbilityUses / abilityUses;
    }

    public int getSliderAttempts() { return sliderAttempts; }
    public int getSliderHits() { return sliderHits; }
    public int getSliderMisses() { return Math.max(0, sliderAttempts - sliderHits); }
    public int getParryAttempts() { return parryAttempts; }
    public int getParrySuccesses() { return parrySuccesses; }

    public double getParryAccuracy() {
        return parryAttempts == 0 ? Double.NaN : (double) parrySuccesses / parryAttempts;
    }

    public double getSliderAccuracy() {
        return sliderAttempts == 0 ? Double.NaN : (double) sliderHits / sliderAttempts;
    }

    public double getSmartDecisionRate() {
        return decisionEvaluations == 0 ? Double.NaN : (double) smartDecisions / decisionEvaluations;
    }
}
