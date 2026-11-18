package com.adaptiverpg.ai;

import com.adaptiverpg.combat.CombatActionType;
import com.adaptiverpg.entities.Enemy;
import com.adaptiverpg.entities.Player;
import com.adaptiverpg.entities.enemies.Goblin;
import com.adaptiverpg.entities.enemies.Orc;
import com.adaptiverpg.entities.enemies.Skeleton;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class EnemyAITest {

    @Test
    void orcCountersRepeatedDefendingWithGuardBreak() {
        Player player = new Player("Hero");
        Enemy orc = new Orc();
        orc.applyDifficultyModifiers(1.0, 1.0, 0.7, 1.0);

        PlayerTendencyTracker tracker = new PlayerTendencyTracker();
        tracker.recordAction(CombatActionType.DEFEND);
        tracker.recordAction(CombatActionType.DEFEND);

        EnemyIntent intent = orc.chooseIntent(player, tracker, new Random(10L));
        assertEquals(EnemyIntent.GUARD_BREAK, intent);
    }

    @Test
    void goblinInterruptsFrequentAbilityUsers() {
        Player player = new Player("Hero");
        Enemy goblin = new Goblin();
        goblin.applyDifficultyModifiers(1.0, 1.0, 0.8, 1.0);

        PlayerTendencyTracker tracker = new PlayerTendencyTracker();
        tracker.recordAction(CombatActionType.ABILITY);
        tracker.recordAction(CombatActionType.ABILITY);

        EnemyIntent intent = goblin.chooseIntent(player, tracker, new Random(11L));
        assertEquals(EnemyIntent.INTERRUPT, intent);
    }

    @Test
    void skeletonRaisesBoneShieldAgainstHeavyPhysicalSpam() {
        Player player = new Player("Hero");
        Enemy skeleton = new Skeleton();
        skeleton.applyDifficultyModifiers(1.0, 1.0, 0.5, 1.0);

        PlayerTendencyTracker tracker = new PlayerTendencyTracker();
        tracker.recordAction(CombatActionType.ATTACK);
        tracker.recordAction(CombatActionType.ATTACK);
        tracker.recordAction(CombatActionType.ATTACK);

        EnemyIntent intent = skeleton.chooseIntent(player, tracker, new Random(12L));
        assertEquals(EnemyIntent.BONE_SHIELD, intent);
    }
}
