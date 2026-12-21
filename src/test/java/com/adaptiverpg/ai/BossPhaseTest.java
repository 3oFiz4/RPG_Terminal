package com.adaptiverpg.ai;

import com.adaptiverpg.combat.CombatAction;
import com.adaptiverpg.combat.CombatActionType;
import com.adaptiverpg.combat.CombatEngine;
import com.adaptiverpg.combat.CombatResult;
import com.adaptiverpg.entities.Enemy;
import com.adaptiverpg.entities.Player;
import com.adaptiverpg.entities.enemies.Minotaur;
import com.adaptiverpg.renderer.Element;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class BossPhaseTest {

    @Test
    void bossTransitionsToPhaseTwoAtHalfHpShiftsElementAndCountersSpammedAction() {
        Minotaur boss = new Minotaur();
        boss.setElement(Element.FIRE);
        PlayerTendencyTracker tracker = new PlayerTendencyTracker();
        tracker.recordAction(CombatActionType.DEFEND);
        tracker.recordAction(CombatActionType.DEFEND);
        tracker.recordAction(CombatActionType.DEFEND);

        // Di atas 50% HP: tetap Fase 1
        boss.setHpDirectly((int) Math.ceil(boss.getEffectiveMaxHp() * 0.70));
        assertTrue(boss.tryTriggerPhaseTwo(tracker).isEmpty());
        assertEquals(1, boss.getPhase());

        // Di <= 50% HP: masuk Fase 2, ganti elemen, counter DEFEND -> GUARD_CRUSHER
        boss.setHpDirectly(boss.getEffectiveMaxHp() / 2);
        var msg = boss.tryTriggerPhaseTwo(tracker);
        assertTrue(msg.isPresent());
        assertTrue(msg.get().contains("FASE 2"));
        assertTrue(boss.isPhaseTwo());
        assertEquals(BossPhaseStance.GUARD_CRUSHER, boss.getPhaseStance());
        assertNotEquals(Element.FIRE, boss.getElement(), "Elemen bos harus berganti saat Fase 2.");
    }

    @Test
    void phaseTwoCounterStrikeReflectsMeleeDamageAndBloodPressureReducesHeal() {
        Player player = new Player("Hero");
        Enemy boss = new Minotaur();
        boss.setElement(Element.SAND);
        CombatEngine engine = new CombatEngine(new Random(17L));
        engine.startEncounter(player, boss);

        // Spam ATTACK lalu turunkan HP bos ke <= 50%
        boss.setHpDirectly(boss.getEffectiveMaxHp() / 2 + 5);
        CombatEngine.PlayerPhaseOutcome phase1 = engine.executePlayerPhase(player, boss, CombatAction.attack(), 1.0, false);
        assertTrue(boss.isPhaseTwo(), "Bos harus masuk Fase 2 saat HP turun <= 50%.");
        assertEquals(BossPhaseStance.COUNTER_STRIKE, boss.getPhaseStance());
        assertTrue(phase1.logs().stream().anyMatch(l -> l.contains("FASE 2")));

        // Serangan berikutnya pada Fase 2 Counter Strike harus memantulkan damage ke pemain
        int hpBeforeReflect = player.getHp();
        CombatEngine.PlayerPhaseOutcome phase2 = engine.executePlayerPhase(player, boss, CombatAction.attack(), 1.0, false);
        assertTrue(player.getHp() < hpBeforeReflect, "Tangkisan Balik harus memantulkan kerusakan fisik.");
        assertTrue(phase2.logs().stream().anyMatch(l -> l.contains("Tangkisan Balik")));

        // Uji Blood Pressure mengurangi efektivitas ramuan
        Player p2 = new Player("Hero2");
        p2.takeDamage(60);
        Enemy boss2 = new Minotaur();
        boss2.setElement(Element.FIRE);
        PlayerTendencyTracker itemTracker = new PlayerTendencyTracker();
        itemTracker.recordAction(CombatActionType.ITEM);
        itemTracker.recordAction(CombatActionType.ITEM);
        boss2.setHpDirectly(boss2.getEffectiveMaxHp() / 2);
        boss2.tryTriggerPhaseTwo(itemTracker);
        assertEquals(BossPhaseStance.BLOOD_PRESSURE, boss2.getPhaseStance());

        CombatEngine engine2 = new CombatEngine(new Random(19L));
        int hpBeforeHeal = p2.getHp();
        CombatEngine.PlayerPhaseOutcome healOut = engine2.executePlayerPhase(p2, boss2, CombatAction.item("health_potion"), 1.0, false);
        int healed = p2.getHp() - hpBeforeHeal;
        assertTrue(healed < 40 && healed > 0, "Tekanan Darah bos harus menekan penyembuhan ramuan (-35%).");
        assertTrue(healOut.logs().stream().anyMatch(l -> l.contains("Tekanan Darah")));
    }

    @Test
    void phaseTwoGuardCrusherBossStronglyFavorsGuardBreak() {
        Player player = new Player("Hero");
        Minotaur boss = new Minotaur();
        PlayerTendencyTracker tracker = new PlayerTendencyTracker();
        tracker.recordAction(CombatActionType.DEFEND);
        tracker.recordAction(CombatActionType.DEFEND);
        boss.setHpDirectly(boss.getEffectiveMaxHp() / 2);
        boss.tryTriggerPhaseTwo(tracker);

        int guardBreaks = 0;
        Random rng = new Random(42L);
        for (int i = 0; i < 40; i++) {
            if (boss.chooseIntent(player, tracker, rng) == EnemyIntent.GUARD_BREAK) {
                guardBreaks++;
            }
        }
        assertTrue(guardBreaks >= 20, "Bos Fase 2 Penghancur Perisai harus dominan memilih GUARD_BREAK.");
    }
}
