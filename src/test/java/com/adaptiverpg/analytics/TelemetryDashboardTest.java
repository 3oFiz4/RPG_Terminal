package com.adaptiverpg.analytics;

import com.adaptiverpg.ai.EnemyAI;
import com.adaptiverpg.ai.EnemyIntent;
import com.adaptiverpg.ai.PlayerTendencyTracker;
import com.adaptiverpg.combat.CombatActionType;
import com.adaptiverpg.engine.GameConfig;
import com.adaptiverpg.engine.GameEngine;
import com.adaptiverpg.entities.enemies.Orc;
import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.renderer.TerminalRenderer;
import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.terminal.virtual.DefaultVirtualTerminal;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TelemetryDashboardTest {

    @Test
    void tracksSkillCurveParryAccuracyAndAiDecisionExplanations() throws IOException {
        GameEngine engine = new GameEngine(GameConfig.defaults(), new Random(33L));
        engine.handleInput(InputAction.OPTION_1); // MAIN_MENU -> EXPLORATION

        Orc orc = new Orc();
        orc.setHpDirectly(35);
        engine.beginEncounter(orc);
        engine.recordInteractiveParryOutcome(true);
        engine.recordInteractiveParryOutcome(false);

        int guard = 0;
        while (engine.getState().name().equals("COMBAT") && guard++ < 12) {
            engine.handleInput(guard == 1 ? InputAction.OPTION_4 : InputAction.OPTION_1);
        }

        PlayerTelemetry tel = engine.getTelemetry();
        assertEquals(1, tel.getSkillCurve().size());
        assertEquals(2, tel.getTotalParryAttempts());
        assertEquals(1, tel.getTotalParrySuccesses());
        assertEquals(0.5, tel.getOverallParryAccuracy(), 1e-6);
        assertFalse(tel.getAiDecisions().isEmpty(), "Alasan keputusan AI musuh harus tercatat.");

        // Buka dasbor analitik dan pastikan ter-render tanpa galat di buffer lebar dan kompak
        engine.handleInput(InputAction.OPEN_TELEMETRY);
        assertTrue(engine.isTelemetryDashboardOpen());

        try (TerminalRenderer renderer = new TerminalRenderer(new DefaultVirtualTerminal(new TerminalSize(148, 42)))) {
            renderer.initialize();
            engine.renderToBuffer(renderer.getBuffer());
            assertTrue(renderer.render() > 0);
        }

        engine.handleInput(InputAction.CANCEL);
        assertFalse(engine.isTelemetryDashboardOpen());
    }

    @Test
    void enemyAiExplanationMentionsPlayerTendencyReason() {
        Orc orc = new Orc();
        PlayerTendencyTracker tracker = new PlayerTendencyTracker();
        tracker.recordAction(CombatActionType.DEFEND);
        tracker.recordAction(CombatActionType.DEFEND);

        String reason = EnemyAI.explainDecision(orc, EnemyIntent.GUARD_BREAK, tracker);
        assertTrue(reason.contains("bertahan"), "Penjelasan AI harus menjelaskan pola bertahan pemain: " + reason);
        assertTrue(reason.contains("Penghancur Perisai"));
    }
}
