package com.adaptiverpg.integration;

import com.adaptiverpg.engine.GameConfig;
import com.adaptiverpg.engine.GameEngine;
import com.adaptiverpg.engine.GameState;
import com.adaptiverpg.engine.SaveManager;
import com.adaptiverpg.engine.WorldMap;
import com.adaptiverpg.entities.Enemy;
import com.adaptiverpg.entities.enemies.EnemyFactory;
import com.adaptiverpg.entities.enemies.Goblin;
import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.inventory.Armor;
import com.adaptiverpg.inventory.Potion;
import com.adaptiverpg.inventory.Weapon;
import com.adaptiverpg.renderer.ColorPalette;
import com.adaptiverpg.renderer.Sprite;
import com.adaptiverpg.renderer.SpriteLoader;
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

    @Test
    void wideBufferRendersPixelSpritesAndInteractiveOverlays() throws IOException {
        SpriteLoader loader = new SpriteLoader();
        for (String id : new String[]{"hero", "goblin", "orc", "skeleton"}) {
            Sprite s = loader.getOrLoadBuiltIn(id);
            assertEquals(16, s.getWidth(), "Upgraded sprite width should be 16 for " + id);
            assertEquals(14, s.getHeight(), "Upgraded sprite height should be 14 for " + id);
        }

        DefaultVirtualTerminal vt = new DefaultVirtualTerminal(new TerminalSize(124, 36));
        GameEngine engine = new GameEngine(GameConfig.defaults(), new Random(12L));
        try (TerminalRenderer renderer = new TerminalRenderer(vt)) {
            renderer.initialize();

            // Main Menu
            engine.renderToBuffer(renderer.getBuffer());
            assertTrue(renderer.render() > 0);

            // Exploration (Pixelated grass map)
            engine.handleInput(InputAction.OPTION_1);
            engine.renderToBuffer(renderer.getBuffer());
            assertTrue(renderer.render() > 0);

            // Combat with multi-stage timing bar + parry slider + projectile + popup overlays
            engine.beginEncounter(new Goblin());
            engine.getCombatVisual().setTimingBar(true, 0.5, 0.45, 0.10, 2, 3, new int[]{1, 0, 0}, "MULTI-STRIKE!");
            engine.renderToBuffer(renderer.getBuffer());
            assertTrue(renderer.render() > 0);
            engine.getCombatVisual().setTimingBar(false, 0.5, null);
            engine.getCombatVisual().setEnemySlider(true, 0.55, 0.55, 0.11, "ORC STRIKE SLIDER", "ENEMY PERFECT!");
            engine.renderToBuffer(renderer.getBuffer());
            assertTrue(renderer.render() > 0);
            engine.getCombatVisual().setEnemySlider(false, 0.0, 0.50, 0.11, null, "");
            engine.getCombatVisual().setParryWindow(true, 0.55, 0.55, 0.10, "PARRY NOW!");
            engine.getCombatVisual().setProjectile(">>> SLASH! >>>", 0.5, ColorPalette.HIGHLIGHT);
            engine.getCombatVisual().setEnemyPopup("PERFECT! (3/3) -34", ColorPalette.HIGHLIGHT);
            engine.renderToBuffer(renderer.getBuffer());
            assertTrue(renderer.render() > 0);
        }
    }

    @Test
    void treasureChestGrantsLootOnceAndTurnsToFloor() {
        WorldMap map = new WorldMap();
        assertEquals(WorldMap.Tile.TREASURE, map.getTile(2, 8));
        map.setPlayerPosition(2, 8);
        assertTrue(map.collectTreasureIfPresent());
        assertEquals(WorldMap.Tile.FLOOR, map.getTile(2, 8));
        assertFalse(map.collectTreasureIfPresent());
    }

    @Test
    void multiStagePortalAndSixMythicalBossesAndNewItemsWorkCleanly() throws IOException {
        EnemyFactory factory = new EnemyFactory();
        String[] bosses = {"cerberus", "medusa", "hydra", "chimera", "cyclops", "minotaur"};
        SpriteLoader loader = new SpriteLoader();
        for (String bossId : bosses) {
            Enemy boss = factory.createBoss(bossId);
            assertTrue(boss.isBoss(), bossId + " should be marked as boss.");
            Sprite s = loader.getOrLoadBuiltIn(boss.getSpriteId());
            assertTrue(s.getWidth() >= 16 && s.getHeight() >= 14);
        }

        WorldMap map = new WorldMap();
        assertEquals(0, map.getCurrentStage());
        map.setPlayerPosition(27, 5);
        assertTrue(map.tryUsePortal());
        assertEquals(1, map.getCurrentStage());

        map.setStage(2, 25, 4);
        map.setPlayerPosition(25, 5);
        assertEquals("minotaur", map.getBossIdAtCurrentTile().orElseThrow());

        GameEngine engine = new GameEngine(GameConfig.defaults(), new Random(21L));
        engine.handleInput(InputAction.OPTION_1); // MAIN_MENU -> EXPLORATION
        engine.getPlayer().getInventory().addItem(Weapon.mythrilFang(), 1);
        engine.getPlayer().getInventory().addItem(Armor.minotaurAegis(), 1);
        engine.getPlayer().getInventory().addItem(Potion.heroicDraught(), 1);
        assertEquals(1, engine.getPlayer().getInventory().getGearItems().size() >= 2 ? 1 : 0);

        DefaultVirtualTerminal vt = new DefaultVirtualTerminal(new TerminalSize(148, 42));
        try (TerminalRenderer renderer = new TerminalRenderer(vt)) {
            renderer.initialize();
            engine.beginEncounter(factory.createBoss("minotaur"));
            engine.renderToBuffer(renderer.getBuffer());
            assertTrue(renderer.render() > 0);
        }

        // Higher Bayesian difficulty yields richer chest rewards
        GameConfig easyCfg = new GameConfig.Builder().difficultyMode(GameConfig.DifficultyMode.FIXED_EASY).build();
        GameConfig apollyonCfg = new GameConfig.Builder().difficultyMode(GameConfig.DifficultyMode.FIXED_APOLLYON).build();
        GameEngine easyEng = new GameEngine(easyCfg, new Random(5L));
        GameEngine apollyonEng = new GameEngine(apollyonCfg, new Random(5L));
        easyEng.handleInput(InputAction.OPTION_1);
        apollyonEng.handleInput(InputAction.OPTION_1);
        easyEng.getWorldMap().setPlayerPosition(2, 7);
        apollyonEng.getWorldMap().setPlayerPosition(2, 7);
        easyEng.handleInput(InputAction.DOWN); // step onto chest (2,8)
        apollyonEng.handleInput(InputAction.DOWN);
        assertTrue(apollyonEng.getPlayer().getGold() > easyEng.getPlayer().getGold());
        assertTrue(apollyonEng.getPlayer().getInventory().getQuantity("mythril_fang") > 0);
    }
}
