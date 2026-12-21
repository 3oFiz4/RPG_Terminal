package com.adaptiverpg.engine;

import com.adaptiverpg.entities.Pet;
import com.adaptiverpg.entities.enemies.Orc;
import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.input.InputHandler;
import com.adaptiverpg.inventory.Weapon;
import com.adaptiverpg.renderer.ScreenBuffer;
import com.adaptiverpg.renderer.TerminalRenderer;
import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.terminal.virtual.DefaultVirtualTerminal;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class AdminCheatTest {

    @Test
    void commaTriggersHiddenAdminMenuAndNormalUiDoesNotRevealIt() throws IOException {
        assertEquals(InputAction.OPEN_ADMIN, InputHandler.translate(new KeyStroke(',', false, false)));

        GameEngine engine = new GameEngine(GameConfig.defaults(), new Random(1L));
        engine.handleInput(InputAction.OPTION_1); // MAIN_MENU -> EXPLORATION
        assertFalse(engine.isAdminMenuOpen());

        ScreenBuffer buf = new ScreenBuffer(148, 42);
        engine.renderToBuffer(buf);
        String renderedNormal = extractBufferText(buf);
        assertFalse(renderedNormal.contains("ADMIN"), "Panel Admin harus tersembunyi di UI normal.");
        assertFalse(renderedNormal.contains("CHEAT"), "Label Cheat tidak boleh muncul di UI normal.");

        // Tekan ',' -> Panel Admin terbuka
        engine.handleInput(InputAction.OPEN_ADMIN);
        assertTrue(engine.isAdminMenuOpen());
        engine.renderToBuffer(buf);
        String renderedAdmin = extractBufferText(buf);
        assertTrue(renderedAdmin.contains("PANEL ADMIN"), "Panel Admin harus tampil setelah menekan ','.");

        engine.handleInput(InputAction.OPEN_ADMIN);
        assertFalse(engine.isAdminMenuOpen());
    }

    @Test
    void godModePreventsDamageAndMpLoss() {
        GameEngine engine = new GameEngine(GameConfig.defaults(), new Random(2L));
        engine.handleInput(InputAction.OPTION_1);
        engine.handleInput(InputAction.OPEN_ADMIN);
        engine.handleInput(InputAction.OPTION_1); // Aktifkan Mode Dewa

        assertTrue(engine.isGodModeEnabled());
        int hpBefore = engine.getPlayer().getHp();
        int mpBefore = engine.getPlayer().getMp();

        assertEquals(0, engine.getPlayer().takeDamage(999));
        assertTrue(engine.getPlayer().spendMp(25));
        assertEquals(0, engine.getPlayer().drainMp(20));
        assertEquals(hpBefore, engine.getPlayer().getHp());
        assertEquals(mpBefore, engine.getPlayer().getMp());
    }

    @Test
    void grantAllItemsCheatGivesAllWeaponsPetsPotionsAndSkills() {
        GameEngine engine = new GameEngine(GameConfig.defaults(), new Random(3L));
        engine.handleInput(InputAction.OPTION_1);
        engine.handleInput(InputAction.OPEN_ADMIN);
        engine.handleInput(InputAction.OPTION_2); // Dapatkan Semua Item

        assertEquals(Weapon.allCatalogWeapons().size(), engine.getCodex().getDiscoveredWeapons().size());
        assertEquals(Pet.values().length, engine.getPlayer().getPets().size());
        assertTrue(engine.getPlayer().getGold() >= 9999);
        assertTrue(engine.getPlayer().getInventory().getQuantity("heroic_draught") >= 9);
        assertTrue(engine.getPlayer().getInventory().getQuantity("magic_power") >= 9);
    }

    @Test
    void stageDoorCheatUnlocksLockedPortalsAndTeleportsToAnyStage() {
        GameEngine engine = new GameEngine(GameConfig.defaults(), new Random(4L));
        engine.handleInput(InputAction.OPTION_1);

        // Tanpa cheat: portal terkunci saat bos masih hidup
        engine.getWorldMap().setPlayerPosition(26, 5);
        engine.handleInput(InputAction.RIGHT); // mencoba masuk portal (27, 5)
        assertEquals(0, engine.getWorldMap().getCurrentStage(), "Portal harus terkunci sebelum bos dikalahkan.");

        // Aktifkan cheat buka pintu portal
        engine.handleInput(InputAction.OPEN_ADMIN);
        engine.handleInput(InputAction.OPTION_3);
        engine.handleInput(InputAction.CANCEL);
        assertTrue(engine.isUnlockAllStageDoorsEnabled());

        engine.handleInput(InputAction.RIGHT); // sekarang bisa masuk portal!
        assertEquals(1, engine.getWorldMap().getCurrentStage());

        // Lompat langsung ke Stage 5 (index 4)
        engine.handleInput(InputAction.OPEN_ADMIN);
        engine.handleInput(InputAction.RIGHT); // 2
        engine.handleInput(InputAction.RIGHT); // 3
        engine.handleInput(InputAction.RIGHT); // 4
        engine.handleInput(InputAction.OPTION_5);
        assertEquals(4, engine.getWorldMap().getCurrentStage());
        assertFalse(engine.isAdminMenuOpen());
    }

    @Test
    void autoPerfectCheatGuaranteesPerfectAttackAndParry() {
        GameEngine engine = new GameEngine(GameConfig.defaults(), new Random(5L));
        engine.handleInput(InputAction.OPTION_1);
        engine.handleInput(InputAction.OPEN_ADMIN);
        engine.handleInput(InputAction.OPTION_4); // Auto-Perfect
        engine.handleInput(InputAction.CANCEL);
        assertTrue(engine.isAutoPerfectCheatEnabled());

        Orc orc = new Orc();
        orc.setHpDirectly(200);
        engine.beginEncounter(orc);
        engine.handleInput(InputAction.OPTION_1); // Serang -> otomatis crit & parry

        assertTrue(engine.getPlayer().getHp() > 0);
        if (engine.getTelemetry().getTotalParryAttempts() > 0) {
            assertEquals(1.0, engine.getTelemetry().getOverallParryAccuracy(), 1e-6);
        }
    }

    private static String extractBufferText(ScreenBuffer buffer) {
        StringBuilder sb = new StringBuilder();
        for (int y = 0; y < buffer.getHeight(); y++) {
            for (int x = 0; x < buffer.getWidth(); x++) {
                sb.append(buffer.getCell(x, y).getCharacter());
            }
            sb.append('\n');
        }
        return sb.toString();
    }
}
