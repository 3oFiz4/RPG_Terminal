package com.adaptiverpg.engine;

import com.adaptiverpg.analytics.DifficultyTier;
import com.adaptiverpg.combat.CombatDialogue;
import com.adaptiverpg.entities.enemies.Goblin;
import com.adaptiverpg.entities.enemies.Minotaur;
import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.renderer.TerminalRenderer;
import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.input.KeyType;
import com.googlecode.lanterna.terminal.virtual.DefaultVirtualTerminal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CombatPolishAndFlowTest {

    @Test
    void playerCanStillMoveFreelyWhenNearMonsterInsteadOfFreezing(@TempDir Path tempDir) {
        GameConfig config = new GameConfig.Builder()
            .saveFilePath(tempDir.resolve("rpg_save.properties"))
            .build();
        GameEngine engine = new GameEngine(config, new Random(7L));
        engine.handleInput(InputAction.OPTION_1); // EXPLORATION

        WorldMap map = engine.getWorldMap();
        // Find a monster tile and place player next to an open adjacent tile
        int mx = -1, my = -1;
        for (int y = 1; y < map.getHeight() - 1 && mx < 0; y++) {
            for (int x = 1; x < map.getWidth() - 1; x++) {
                if (map.isMonster(x, y)) {
                    mx = x;
                    my = y;
                    break;
                }
            }
        }
        assertTrue(mx > 0, "Stage 0 should contain at least one monster");

        // Place player on a walkable tile adjacent to the monster, with another walkable tile to retreat to
        int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        int startX = -1, startY = -1;
        InputAction retreatAction = null;
        for (int[] d : dirs) {
            int px = mx + d[0];
            int py = my + d[1];
            if (map.getTile(px, py) == WorldMap.Tile.FLOOR && !map.isMonster(px, py)) {
                // Find a direction away from the monster that is also walkable
                for (int[] away : dirs) {
                    int ax = px + away[0];
                    int ay = py + away[1];
                    if ((ax != mx || ay != my) && map.getTile(ax, ay) == WorldMap.Tile.FLOOR && !map.isMonster(ax, ay)) {
                        startX = px;
                        startY = py;
                        retreatAction = away[0] == -1 ? InputAction.LEFT
                            : away[0] == 1 ? InputAction.RIGHT
                            : away[1] == -1 ? InputAction.UP : InputAction.DOWN;
                        break;
                    }
                }
                if (retreatAction != null) break;
            }
        }
        assertNotNull(retreatAction, "Should find an open tile adjacent to a monster");

        map.setStage(0, startX, startY);
        // Bump toward monster to trigger fight offer
        InputAction towardMonster = mx < startX ? InputAction.LEFT
            : mx > startX ? InputAction.RIGHT
            : my < startY ? InputAction.UP : InputAction.DOWN;
        engine.handleInput(towardMonster);
        assertTrue(engine.isAwaitingChoice(), "Fight choice should be offered when adjacent to monster");

        // Player moves away without pressing [2] - movement must NOT be frozen!
        engine.handleInput(retreatAction);
        assertEquals(GameState.EXPLORATION, engine.getState());
        assertTrue(map.getPlayerX() != startX || map.getPlayerY() != startY,
            "Player movement must remain free even when a monster fight prompt is shown");
    }

    @Test
    void combatDialogueGeneratesHighVarietyOfEnemyTauntsAndPlayerLines() {
        Random rng = new Random(1234L);
        Goblin goblin = new Goblin();
        Minotaur minotaur = new Minotaur();

        Set<String> enemyPhrases = new HashSet<>();
        CombatDialogue.EnemyMood[] moods = CombatDialogue.EnemyMood.values();
        for (int i = 0; i < 60; i++) {
            CombatDialogue.EnemyMood mood = moods[i % moods.length];
            enemyPhrases.add(CombatDialogue.generateEnemyLine(i % 2 == 0 ? goblin : minotaur, mood, rng));
        }
        assertTrue(enemyPhrases.size() >= 35,
            "Combinatorial dialogue should produce high phrase variety, got " + enemyPhrases.size());

        String playerOpening = CombatDialogue.generatePlayerLine(CombatDialogue.PlayerContext.OPENING, rng);
        assertNotNull(playerOpening);
        assertFalse(playerOpening.isBlank());
    }

    @Test
    void battleIntroAndSpeechBubblesRenderCleanlyForNormalAndBossFights(@TempDir Path tempDir) throws IOException {
        GameConfig config = new GameConfig.Builder()
            .saveFilePath(tempDir.resolve("rpg_save.properties"))
            .build();
        GameEngine engine = new GameEngine(config, new Random(99L));
        engine.handleInput(InputAction.OPTION_1);

        try (TerminalRenderer renderer = new TerminalRenderer(new DefaultVirtualTerminal(new TerminalSize(148, 42)))) {
            renderer.initialize();

            // Normal monster encounter + intro + speech bubbles
            engine.beginEncounter(new Goblin());
            assertTrue(engine.consumePendingBattleIntro());
            assertNotNull(engine.getCombatVisual().getHeroSpeech());
            assertNotNull(engine.getCombatVisual().getEnemySpeech());

            for (double p : new double[]{0.1, 0.5, 0.85}) {
                engine.getCombatVisual().setBattleIntro(true, p, false, "Goblin");
                engine.renderToBuffer(renderer.getBuffer());
                assertTrue(renderer.render() >= 0);
            }
            engine.getCombatVisual().setBattleIntro(false, 1.0, false, "Goblin");
            engine.renderToBuffer(renderer.getBuffer());
            assertTrue(renderer.render() > 0);

            // Boss encounter + special boss intro
            engine.transitionTo(GameState.EXPLORATION);
            engine.beginEncounter(new Minotaur());
            assertTrue(engine.consumePendingBattleIntro());
            for (double p : new double[]{0.1, 0.45, 0.85}) {
                engine.getCombatVisual().setBattleIntro(true, p, true, "Minotaur");
                engine.renderToBuffer(renderer.getBuffer());
                assertTrue(renderer.render() >= 0);
            }
        }
    }

    @Test
    void freshGamePromptsPlayerNameAndStoresFriendsSeparatelyInLeaderboard(@TempDir Path tempDir) throws IOException {
        GameConfig config = new GameConfig.Builder()
            .saveFilePath(tempDir.resolve("rpg_save.properties"))
            .promptPlayerName(true)
            .build();
        GameEngine engine = new GameEngine(config, new Random(11L));

        // Pressing [1] Main Baru opens name entry overlay
        engine.handleInput(InputAction.OPTION_1);
        assertTrue(engine.isNameEntryOpen());
        assertEquals(GameState.MAIN_MENU, engine.getState());

        // Type "Budix", backspace 'x', press Enter -> "Budi"
        for (char c : "Budix".toCharArray()) {
            engine.handleNameEntryKey(new KeyStroke(c, false, false));
        }
        engine.handleNameEntryKey(new KeyStroke(KeyType.Backspace));
        assertEquals("Budi", engine.getNameDraft());

        engine.handleNameEntryKey(new KeyStroke(KeyType.Enter));
        assertFalse(engine.isNameEntryOpen());
        assertEquals(GameState.EXPLORATION, engine.getState());
        assertEquals("Budi", engine.getPlayer().getName());

        // Multiple friends on same PC can compare records cleanly
        Leaderboard board = engine.getLeaderboard();
        board.recordRun("Budi", 2, 4, 100, 7, 1, DifficultyTier.SKILLED, "GAME OVER", 120L);
        board.recordRun("Raka", 4, 8, 300, 18, 3, DifficultyTier.EXTREME, "VICTORY", 310L);
        board.recordRun("Siti", 3, 6, 200, 12, 2, DifficultyTier.PRO, "GAME OVER", 210L);
        board.save();

        Leaderboard reloaded = new Leaderboard(board.getStoragePath());
        assertTrue(reloaded.load());
        assertEquals(3, reloaded.getTopRecords().size());
        assertEquals("Raka", reloaded.getTopRecords().get(0).playerName());
        assertEquals("Siti", reloaded.getTopRecords().get(1).playerName());
        assertEquals("Budi", reloaded.getTopRecords().get(2).playerName());
    }
}
