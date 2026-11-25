package com.adaptiverpg.combat;

import com.adaptiverpg.entities.Enemy;
import com.adaptiverpg.entities.Player;
import com.adaptiverpg.entities.enemies.Goblin;
import com.adaptiverpg.entities.enemies.Orc;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CombatEngineTest {

    @Test
    void damageCalculationProducesPositiveDamageAndRespectsDefense() {
        Player player = new Player("Hero");
        Enemy orc = new Orc();
        DamageCalculator calcNormal = new DamageCalculator(new Random(42L));
        DamageCalculator.DamageOutcome normal = calcNormal.calculate(player, orc, 1.0, 0, 0.0, false, false);

        orc.setDefending(true, 0.50);
        DamageCalculator calcDef = new DamageCalculator(new Random(42L));
        DamageCalculator.DamageOutcome guarded = calcDef.calculate(player, orc, 1.0, 0, 0.0, false, false);

        assertTrue(normal.damage() > 0);
        assertTrue(guarded.mitigatedByDefense());
        assertTrue(guarded.damage() <= normal.damage());
    }

    @Test
    void criticalHitIncreasesDamage() {
        Player player = new Player("Hero");
        Enemy goblin = new Goblin();
        DamageCalculator guaranteedCrit = new DamageCalculator(new Random(7L));
        DamageCalculator.DamageOutcome crit = guaranteedCrit.calculate(player, goblin, 1.0, 0, 1.0, false, false);
        assertTrue(crit.critical());
        assertTrue(crit.damage() >= 15);
    }

    @Test
    void abilityCostAndCooldownAreEnforced() {
        CombatEngine engine = new CombatEngine(new Random(1L));
        Player player = new Player("Hero");
        Enemy orc = new Orc();
        engine.startEncounter(player, orc);

        int initialMp = player.getMp();
        CombatResult first = engine.executeTurn(player, orc, CombatAction.ability("fireball"));
        assertNotEquals(CombatResult.Status.INVALID_ACTION, first.getStatus());
        assertEquals(initialMp - 14, player.getMp());

        // Fireball has 2-turn cooldown; immediate reuse must be rejected
        CombatResult second = engine.executeTurn(player, orc, CombatAction.ability("fireball"));
        assertEquals(CombatResult.Status.INVALID_ACTION, second.getStatus());

        // Drain MP and verify insufficient MP rejection
        player.setMpDirectly(0);
        CombatResult noMp = engine.executeTurn(player, orc, CombatAction.ability("quick_strike"));
        assertEquals(CombatResult.Status.INVALID_ACTION, noMp.getStatus());
    }

    @Test
    void playerActsFirstAndDefeatingEnemySkipsEnemyRetaliation() {
        CombatEngine engine = new CombatEngine(new Random(2L));
        Player player = new Player("Hero");
        Enemy goblin = new Goblin();
        goblin.setHpDirectly(5);
        engine.startEncounter(player, goblin);

        int hpBefore = player.getHp();
        CombatResult result = engine.executeTurn(player, goblin, CombatAction.attack());

        assertEquals(CombatResult.Status.PLAYER_VICTORY, result.getStatus());
        assertFalse(goblin.isAlive());
        assertEquals(hpBefore, player.getHp(), "Defeated enemy must not retaliate.");
        assertNull(result.getEnemyIntent());
    }

    @Test
    void playerDefeatIsDetectedAndSubsequentActionsAreInvalid() {
        CombatEngine engine = new CombatEngine(new Random(3L));
        Player player = new Player("Hero");
        player.setHpDirectly(1);
        Enemy orc = new Orc();
        engine.startEncounter(player, orc);

        CombatResult defeat = engine.executeTurn(player, orc, CombatAction.defend());
        assertEquals(CombatResult.Status.PLAYER_DEFEAT, defeat.getStatus());
        assertFalse(player.isAlive());

        CombatResult afterDeath = engine.executeTurn(player, orc, CombatAction.attack());
        assertEquals(CombatResult.Status.INVALID_ACTION, afterDeath.getStatus());
    }

    @Test
    void attackingAlreadyDefeatedEnemyIsRejected() {
        CombatEngine engine = new CombatEngine(new Random(4L));
        Player player = new Player("Hero");
        Enemy goblin = new Goblin();
        goblin.setHpDirectly(0);

        CombatResult result = engine.executeTurn(player, goblin, CombatAction.attack());
        assertEquals(CombatResult.Status.INVALID_ACTION, result.getStatus());
    }

    @Test
    void timingMultiplierAndParryAffectCombatOutcome() {
        CombatEngine engine = new CombatEngine(new Random(11L));
        Player player = new Player("Hero");
        Enemy orc = new Orc();
        engine.startEncounter(player, orc);

        CombatResult timedParried = engine.executeTurn(
            player, orc, CombatAction.attack(), 1.50, true, true
        );
        assertTrue(timedParried.isPlayerCriticalHit(), "Perfect timing should guarantee a critical hit.");
        assertTrue(timedParried.getDamageDealtByPlayer() >= 20);
        if (timedParried.getEnemyIntent() != null && !timedParried.getEnemyIntent().isDefensive()) {
            assertTrue(timedParried.isDefenseSucceeded(), "Parry should register defenseSucceeded.");
            assertTrue(timedParried.getLogEntries().stream().anyMatch(s -> s.contains("PARRIED")));
        }
    }

    @Test
    void enemyParryMitigatesPlayerAttackAndEnemyPerfectLogsCleanly() {
        CombatEngine engine = new CombatEngine(new Random(22L));
        Player player = new Player("Hero");
        Enemy orc = new Orc();
        engine.startEncounter(player, orc);

        CombatEngine.PlayerPhaseOutcome parriedPhase = engine.executePlayerPhase(
            player, orc, CombatAction.attack(), 1.0, false, true
        );
        assertFalse(parriedPhase.isEncounterEnded());
        assertTrue(parriedPhase.logs().stream().anyMatch(s -> s.contains("ENEMY PARRIED")));

        CombatResult enemyResult = engine.executeEnemyPhase(player, orc, parriedPhase, false, 1.32, true);
        if (enemyResult.getEnemyIntent() != null && !enemyResult.getEnemyIntent().isDefensive()) {
            assertTrue(enemyResult.getLogEntries().stream().anyMatch(s -> s.contains("ENEMY PERFECT")));
        }
    }
}
