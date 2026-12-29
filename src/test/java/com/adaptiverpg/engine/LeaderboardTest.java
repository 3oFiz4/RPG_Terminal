package com.adaptiverpg.engine;

import com.adaptiverpg.analytics.DifficultyTier;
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

class LeaderboardTest {

    @Test
    void ranksRunsByScoreAndCapsAtMaxEntries(@TempDir Path tempDir) {
        Leaderboard board = new Leaderboard(tempDir.resolve("leaderboard.properties"));

        int lowScore = Leaderboard.calculateScore(1, 1, 10, 1, 0, DifficultyTier.SKILLED, false);
        int highScore = Leaderboard.calculateScore(4, 8, 250, 20, 3, DifficultyTier.APOLLYON, true);
        assertTrue(highScore > lowScore);

        for (int i = 0; i < 15; i++) {
            board.recordRun(1 + (i % 5), 1 + i, i * 20, i * 2, i / 4, DifficultyTier.SKILLED,
                i % 3 == 0 ? "VICTORY" : "GAME OVER", 60L + i * 10L);
        }

        assertEquals(Leaderboard.MAX_ENTRIES, board.getTopRecords().size());
        assertEquals(15, board.getTotalRunsRecorded());
        for (int i = 1; i < board.getTopRecords().size(); i++) {
            assertTrue(board.getTopRecords().get(i - 1).score() >= board.getTopRecords().get(i).score());
        }
    }

    @Test
    void savesAndLoadsPersonalBestRecords(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("leaderboard.properties");
        Leaderboard original = new Leaderboard(file);

        int rank1 = original.recordRun(2, 4, 120, 8, 1, DifficultyTier.PRO, "GAME OVER", 185L);
        assertEquals(1, rank1);

        int rank2 = original.recordRun(4, 9, 400, 22, 3, DifficultyTier.APOLLYON, "VICTORY", 420L);
        assertEquals(1, rank2);
        original.save();

        Leaderboard loaded = new Leaderboard(file);
        assertTrue(loaded.load());
        assertEquals(2, loaded.getTotalRunsRecorded());
        assertEquals(2, loaded.getTopRecords().size());
        assertTrue(loaded.getBestRecord().isPresent());
        assertEquals("VICTORY", loaded.getBestRecord().get().outcome());
        assertEquals("Apollyon", loaded.getBestRecord().get().difficultyTier());
        assertEquals(4, loaded.getHighestStage());
        assertEquals(9, loaded.getHighestLevel());
        assertEquals(22, loaded.getMostKills());
    }

    @Test
    void leaderboardOverlayOpensAndRendersCleanly(@TempDir Path tempDir) throws IOException {
        GameConfig config = new GameConfig.Builder()
            .saveFilePath(tempDir.resolve("rpg_save.properties"))
            .build();
        GameEngine engine = new GameEngine(config, new Random(42L));

        engine.getLeaderboard().recordRun(3, 6, 180, 12, 2, DifficultyTier.EXTREME, "VICTORY", 245L);

        engine.handleInput(InputAction.OPEN_LEADERBOARD);
        assertTrue(engine.isLeaderboardOpen());

        try (TerminalRenderer renderer = new TerminalRenderer(new DefaultVirtualTerminal(new TerminalSize(148, 42)))) {
            renderer.initialize();
            engine.renderToBuffer(renderer.getBuffer());
            assertTrue(renderer.render() > 0);
        }

        engine.handleInput(InputAction.CANCEL);
        assertFalse(engine.isLeaderboardOpen());
    }
}
