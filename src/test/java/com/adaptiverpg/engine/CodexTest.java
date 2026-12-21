package com.adaptiverpg.engine;

import com.adaptiverpg.analytics.BayesianEstimator;
import com.adaptiverpg.analytics.DifficultyController;
import com.adaptiverpg.analytics.DifficultyTier;
import com.adaptiverpg.entities.Pet;
import com.adaptiverpg.entities.Player;
import com.adaptiverpg.entities.enemies.Minotaur;
import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.inventory.Weapon;
import com.adaptiverpg.renderer.TerminalRenderer;
import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.terminal.virtual.DefaultVirtualTerminal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CodexTest {

    @Test
    void tracksWeaponsPetsBossesAndUnlocksAchievements() {
        Codex codex = new Codex();

        // Pet 6/6 -> KOLEKTOR_PET
        for (Pet pet : Pet.values()) {
            codex.recordPetHatched(pet);
        }
        assertEquals(6, codex.getHatchedPets().size());
        assertTrue(codex.getUnlockedAchievements().contains(Achievement.KOLEKTOR_PET));

        // 8 senjata -> KOLEKTOR_SENJATA
        for (int i = 0; i < 8; i++) {
            codex.recordWeapon(Codex.weaponCatalog().get(i));
        }
        assertTrue(codex.getDiscoveredWeapons().size() >= 8);
        assertTrue(codex.getUnlockedAchievements().contains(Achievement.KOLEKTOR_SENJATA));

        // 5 parry & 5 super-effective & stage 4
        for (int i = 0; i < 5; i++) {
            codex.recordParrySuccess();
            codex.recordSuperEffectiveHit();
        }
        codex.recordStageReached(3);
        assertTrue(codex.getUnlockedAchievements().contains(Achievement.AHLI_TANGKIS));
        assertTrue(codex.getUnlockedAchievements().contains(Achievement.PAKAR_ELEMEN));
        assertTrue(codex.getUnlockedAchievements().contains(Achievement.PENJELAJAH_DALAM));

        // Kalahkan Minotaur Fase 2 pada tingkat Apollyon
        Minotaur minotaur = new Minotaur();
        minotaur.setHpDirectly(minotaur.getEffectiveMaxHp() / 2);
        minotaur.tryTriggerPhaseTwo(null);
        codex.recordEnemyDefeated(minotaur, DifficultyTier.APOLLYON);

        assertEquals(1, codex.getBossDefeatCount("minotaur"));
        assertTrue(codex.getUnlockedAchievements().contains(Achievement.DARAH_PERTAMA));
        assertTrue(codex.getUnlockedAchievements().contains(Achievement.PENAKLUK_BOS));
        assertTrue(codex.getUnlockedAchievements().contains(Achievement.PEMECAH_FASE));
        assertTrue(codex.getUnlockedAchievements().contains(Achievement.PENYINTAS_APOLLYON));
        assertTrue(codex.getUnlockedAchievements().contains(Achievement.JUARA_LABIRIN));
    }

    @Test
    void saveAndLoadPersistsCodexProgress(@TempDir Path tempDir) throws IOException {
        Path saveFile = tempDir.resolve("codex_save.properties");
        GameConfig config = new GameConfig.Builder().saveFilePath(saveFile).build();
        SaveManager saveManager = new SaveManager(saveFile);

        Codex original = new Codex();
        original.recordWeapon(Weapon.keris());
        original.recordPetHatched(Pet.NAGA_ES);
        original.recordEnemyDefeated(new Minotaur(), DifficultyTier.SKILLED);

        saveManager.save(new Player("Hero"), new WorldMap(),
            new BayesianEstimator(config), new DifficultyController(config), original);

        Codex loaded = new Codex();
        assertTrue(saveManager.load(new Player("Hero"), new WorldMap(),
            new BayesianEstimator(config), new DifficultyController(config), loaded));

        assertTrue(loaded.getDiscoveredWeapons().contains("keris"));
        assertTrue(loaded.getHatchedPets().contains(Pet.NAGA_ES));
        assertEquals(1, loaded.getBossDefeatCount("minotaur"));
        assertTrue(loaded.getUnlockedAchievements().contains(Achievement.JUARA_LABIRIN));
    }

    @Test
    void codexOverlayRendersAllFourTabsCleanly() throws IOException {
        GameEngine engine = new GameEngine(GameConfig.defaults(), new Random(55L));
        engine.handleInput(InputAction.OPTION_1); // EXPLORATION
        engine.handleInput(InputAction.OPEN_CODEX);
        assertTrue(engine.isCodexOpen());

        try (TerminalRenderer renderer = new TerminalRenderer(new DefaultVirtualTerminal(new TerminalSize(148, 42)))) {
            renderer.initialize();
            for (InputAction tab : new InputAction[]{
                InputAction.OPTION_1, InputAction.OPTION_2, InputAction.OPTION_3, InputAction.OPTION_4
            }) {
                engine.handleInput(tab);
                engine.renderToBuffer(renderer.getBuffer());
                assertTrue(renderer.render() > 0);
            }
        }
        engine.handleInput(InputAction.CANCEL);
        assertFalse(engine.isCodexOpen());
    }
}
