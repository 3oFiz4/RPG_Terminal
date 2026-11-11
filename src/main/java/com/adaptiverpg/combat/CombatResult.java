package com.adaptiverpg.combat;

import com.adaptiverpg.ai.EnemyIntent;

import java.util.Collections;
import java.util.List;

/**
 * Structured outcome of a single turn in combat, carrying log messages and
 * raw turn metrics for decoupled telemetry recording.
 */
public final class CombatResult {

    public enum Status {
        ONGOING,
        PLAYER_VICTORY,
        PLAYER_DEFEAT,
        FLED,
        INVALID_ACTION
    }

    private final Status status;
    private final List<String> logEntries;
    private final CombatActionType playerActionType;
    private final int damageDealtByPlayer;
    private final int damageReceivedByPlayer;
    private final boolean playerCriticalHit;
    private final boolean defenseSucceeded;
    private final boolean abilityUsedEffective;
    private final boolean ineffectiveAction;
    private final EnemyIntent enemyIntent;

    public CombatResult(
        Status status,
        List<String> logEntries,
        CombatActionType playerActionType,
        int damageDealtByPlayer,
        int damageReceivedByPlayer,
        boolean playerCriticalHit,
        boolean defenseSucceeded,
        boolean abilityUsedEffective,
        boolean ineffectiveAction,
        EnemyIntent enemyIntent
    ) {
        this.status = status;
        this.logEntries = Collections.unmodifiableList(logEntries);
        this.playerActionType = playerActionType;
        this.damageDealtByPlayer = damageDealtByPlayer;
        this.damageReceivedByPlayer = damageReceivedByPlayer;
        this.playerCriticalHit = playerCriticalHit;
        this.defenseSucceeded = defenseSucceeded;
        this.abilityUsedEffective = abilityUsedEffective;
        this.ineffectiveAction = ineffectiveAction;
        this.enemyIntent = enemyIntent;
    }

    public static CombatResult invalid(String reason) {
        return new CombatResult(
            Status.INVALID_ACTION,
            List.of(reason),
            null,
            0,
            0,
            false,
            false,
            false,
            true,
            null
        );
    }

    public Status getStatus() { return status; }
    public List<String> getLogEntries() { return logEntries; }
    public CombatActionType getPlayerActionType() { return playerActionType; }
    public int getDamageDealtByPlayer() { return damageDealtByPlayer; }
    public int getDamageReceivedByPlayer() { return damageReceivedByPlayer; }
    public boolean isPlayerCriticalHit() { return playerCriticalHit; }
    public boolean isDefenseSucceeded() { return defenseSucceeded; }
    public boolean isAbilityUsedEffective() { return abilityUsedEffective; }
    public boolean isIneffectiveAction() { return ineffectiveAction; }
    public EnemyIntent getEnemyIntent() { return enemyIntent; }
    public boolean isEncounterOver() {
        return status == Status.PLAYER_VICTORY || status == Status.PLAYER_DEFEAT || status == Status.FLED;
    }
}
