package com.adaptiverpg.integration;

import com.adaptiverpg.engine.GameConfig;
import com.adaptiverpg.engine.GameEngine;
import com.adaptiverpg.engine.GameState;
import com.adaptiverpg.engine.SaveManager;
import com.adaptiverpg.engine.WorldMap;
import com.adaptiverpg.entities.enemies.Goblin;
import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.renderer.TerminalRenderer;
import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.terminal.virtual.DefaultVirtualTerminal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class GameIntegrationTest {

    @Test
    void fullCombatEncounterEndsInVictoryAndUpdatesTelemetry() {
        GameEngine engine = new GameEngine(GameConfig.defaults(), new Random(42L));
        engine.handleInput(InputAction.OPTION_1); // MAIN_MENU -> EXPLORATION
        assertEquals(GameState.EXPLORATION, engine.getState());

        Goblin goblin = new Goblin();
        goblin.setHpDirectly(12);
        engine.beginEncounter(goblin);
        assertEquals(GameState.COMBAT, engine.getState());

        int guard = 0;
        while (engine.getState() == GameState.COMBAT && guard++ < 10) {
            engine.handleInput(InputAction.OPTION_1); // Attack
        }

        assertEquals(GameState.VICTORY, engine.getState());
        assertEquals(1, engine.getTelemetry().getCompletedEncounterCount());
        assertEquals(1, engine.getTelemetry().getVictoryCount());
    }

    @Test
    void inventoryPotionUsageRestoresHpAndDecrementsCount() {
        GameEngine engine = new GameEngine(GameConfig.defaults(), new Random(99L));
        engine.handleInput(InputAction.OPTION_1); // EXPLORATION
        engine.getPlayer().takeDamage(40);
        int damagedHp = engine.getPlayer().getHp();
        int potsBefore = engine.getPlayer().getInventory().getQuantity("health_potion");

        engine.handleInput(InputAction.OPEN_INVENTORY);
        assertEquals(GameState.INVENTORY, engine.getState());

        engine.handleInput(InputAction.OPTION_1); // Use Health Potion
        assertTrue(engine.getPlayer().getHp() > damagedHp);
        assertEquals(potsBefore - 1, engine.getPlayer().getInventory().getQuantity("health_potion"));
    }

    @Test
    void saveAndLoadRestoresPlayerAndBayesianState(@TempDir Path tempDir) throws IOException {
        Path saveFile = tempDir.resolve("test_save.properties");
        GameConfig config = new GameConfig.Builder().saveFilePath(saveFile).build();
        GameEngine engine = new GameEngine(config, new Random(7L));
        engine.getPlayer().grantRewards(45, 80);
        engine.getBayesianEstimator().restoreState(0.10, 0.30, 0.60, 5);
        engine.getDifficultyController().restoreScalar(1.22);

        SaveManager manager = new SaveManager(saveFile);
        WorldMap map = new WorldMap();
        map.setPlayerPosition(5, 4);
        manager.save(engine.getPlayer(), map, engine.getBayesianEstimator(), engine.getDifficultyController());

        GameEngine loaded = new GameEngine(config, new Random(7L));
        WorldMap loadedMap = new WorldMap();
        assertTrue(manager.load(loaded.getPlayer(), loadedMap, loaded.getBayesianEstimator(), loaded.getDifficultyController()));

        assertEquals(engine.getPlayer().getGold(), loaded.getPlayer().getGold());
        assertEquals(5, loadedMap.getPlayerX());
        assertEquals(5, loaded.getBayesianEstimator().getCurrentModel().getObservationUpdates());
        assertEquals(1.22, loaded.getDifficultyController().getCurrentScalar(), 1e-6);
    }

    @Test
    void terminalRendererRendersEngineViewsAndClosesCleanly() throws IOException {
        DefaultVirtualTerminal vt = new DefaultVirtualTerminal(new TerminalSize(80, 24));
        GameEngine engine = new GameEngine(GameConfig.defaults(), new Random(5L));

        TerminalRenderer renderer = new TerminalRenderer(vt);
        renderer.initialize();
        engine.renderToBuffer(renderer.getBuffer());
        assertTrue(renderer.render() > 0);

        renderer.close();
        assertFalse(renderer.isInitialized());
    }
}
