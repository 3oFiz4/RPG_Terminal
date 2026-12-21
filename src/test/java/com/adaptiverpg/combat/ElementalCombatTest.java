package com.adaptiverpg.combat;

import com.adaptiverpg.entities.Player;
import com.adaptiverpg.entities.enemies.Goblin;
import com.adaptiverpg.entities.enemies.Orc;
import com.adaptiverpg.inventory.Weapon;
import com.adaptiverpg.renderer.Element;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ElementalCombatTest {

    @Test
    void elementalChartMatchesBiomeWeaknessesAndResistances() {
        assertEquals(1.5, ElementalAffinity.multiplier(Element.FIRE, Element.ICE), 1e-6);
        assertEquals(1.5, ElementalAffinity.multiplier(Element.ICE, Element.FIRE), 1e-6);
        assertEquals(0.7, ElementalAffinity.multiplier(Element.FIRE, Element.FIRE), 1e-6);
        assertEquals(0.7, ElementalAffinity.multiplier(Element.ICE, Element.ICE), 1e-6);
        assertEquals(1.0, ElementalAffinity.multiplier(Element.NEUTRAL, Element.FIRE), 1e-6);

        assertTrue(ElementalAffinity.isSuperEffective(Element.FIRE, Element.ICE));
        assertTrue(ElementalAffinity.isResisted(Element.FIRE, Element.FIRE));
        assertEquals(StatusEffect.BURN, ElementalAffinity.statusFor(Element.FIRE).orElseThrow());
        assertEquals(StatusEffect.FREEZE, ElementalAffinity.statusFor(Element.ICE).orElseThrow());
        assertEquals(StatusEffect.POISON, ElementalAffinity.statusFor(Element.POISON).orElseThrow());
        assertEquals(StatusEffect.SHOCK, ElementalAffinity.statusFor(Element.THUNDER).orElseThrow());
        assertEquals(StatusEffect.VOID, ElementalAffinity.statusFor(Element.VOID).orElseThrow());
    }

    @Test
    void fireDealsHigherDamageToIceEnemyThanToFireEnemy() {
        Player p1 = new Player("Hero");
        p1.equipWeapon(Weapon.flameKatana());
        Orc iceOrc = new Orc();
        iceOrc.setElement(Element.ICE);

        CombatEngine eng1 = new CombatEngine(new Random(7L));
        eng1.startEncounter(p1, iceOrc);
        CombatEngine.PlayerPhaseOutcome outIce = eng1.executePlayerPhase(p1, iceOrc, CombatAction.attack(), 1.0, false);

        Player p2 = new Player("Hero");
        p2.equipWeapon(Weapon.flameKatana());
        Orc fireOrc = new Orc();
        fireOrc.setElement(Element.FIRE);

        CombatEngine eng2 = new CombatEngine(new Random(7L));
        eng2.startEncounter(p2, fireOrc);
        CombatEngine.PlayerPhaseOutcome outFire = eng2.executePlayerPhase(p2, fireOrc, CombatAction.attack(), 1.0, false);

        assertTrue(outIce.damageDealt() > outFire.damageDealt(),
            "Serangan api harus menghasilkan kerusakan lebih besar pada musuh ES daripada musuh API.");
        assertTrue(eng1.isLastTurnSuperEffective());
        assertFalse(eng2.isLastTurnSuperEffective());
    }

    @Test
    void burnAndStackingPoisonDealDamageOverTime() {
        Orc orc = new Orc();
        int initialHp = orc.getHp();
        orc.applyStatus(StatusEffect.BURN, 2);
        orc.applyStatus(StatusEffect.POISON, 3);
        orc.applyStatus(StatusEffect.POISON, 3); // 2 stacks

        assertEquals(2, orc.getStatusStacks(StatusEffect.POISON));
        var tick = orc.tickStatusEffects(new Random(1L));
        assertTrue(tick.totalDamage() > 0);
        assertEquals(initialHp - tick.totalDamage(), orc.getHp());
        assertTrue(tick.logs().stream().anyMatch(l -> l.contains("BAKAR")));
        assertTrue(tick.logs().stream().anyMatch(l -> l.contains("RACUN (x2)")));
    }

    @Test
    void freezeSkipsEnemyTurnInCombat() {
        Player player = new Player("Hero");
        Goblin goblin = new Goblin();
        goblin.setHpDirectly(80);
        goblin.applyStatus(StatusEffect.FREEZE, 1);

        CombatEngine engine = new CombatEngine(new Random(10L));
        CombatEngine.PlayerPhaseOutcome phase = engine.executePlayerPhase(player, goblin, CombatAction.defend(), 1.0, false);
        CombatResult result = engine.executeEnemyPhase(player, goblin, phase, false);

        assertEquals(0, result.getDamageReceivedByPlayer(), "Musuh beku harus melewatkan serangannya.");
        assertNull(result.getEnemyIntent());
        assertTrue(result.getLogEntries().stream().anyMatch(l -> l.contains("MEMBEKU")));
        assertFalse(goblin.hasStatus(StatusEffect.FREEZE), "Beku 1 giliran harus habis setelah giliran terlewati.");
    }

    @Test
    void voidStatusShredsEffectiveDefense() {
        Orc orc = new Orc();
        int baseDef = orc.getEffectiveDefense();
        orc.applyStatus(StatusEffect.VOID, 3);
        int shreddedDef = orc.getEffectiveDefense();
        assertTrue(shreddedDef < baseDef, "Efek Hampa harus mengurangi DEF efektif musuh.");
    }
}
