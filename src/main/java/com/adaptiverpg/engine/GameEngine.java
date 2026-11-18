package com.adaptiverpg.engine;

import com.adaptiverpg.ai.EnemyIntent;
import com.adaptiverpg.analytics.BayesianEstimator;
import com.adaptiverpg.analytics.DifficultyController;
import com.adaptiverpg.analytics.DifficultyProfile;
import com.adaptiverpg.analytics.EncounterTelemetry;
import com.adaptiverpg.analytics.PlayerSkillModel;
import com.adaptiverpg.analytics.PlayerTelemetry;
import com.adaptiverpg.analytics.SkillLevel;
import com.adaptiverpg.combat.Ability;
import com.adaptiverpg.combat.CombatAction;
import com.adaptiverpg.combat.CombatActionType;
import com.adaptiverpg.combat.CombatEngine;
import com.adaptiverpg.combat.CombatResult;
import com.adaptiverpg.entities.Enemy;
import com.adaptiverpg.entities.Player;
import com.adaptiverpg.entities.enemies.EnemyFactory;
import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.inventory.Inventory;
import com.adaptiverpg.inventory.Potion;
import com.adaptiverpg.renderer.ColorPalette;
import com.adaptiverpg.renderer.RenderMode;
import com.adaptiverpg.renderer.ScreenBuffer;
import com.adaptiverpg.renderer.Sprite;
import com.adaptiverpg.renderer.SpriteLoader;
import com.googlecode.lanterna.TextColor;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Coordinates game state transitions, exploration, combat sessions, telemetry hooks,
 * and UI composition onto ScreenBuffer without coupling to Lanterna directly.
 */
public final class GameEngine {

    private enum CombatSubMenu {
        ROOT,
        ABILITIES,
        ITEMS
    }

    private static final int MAX_COMBAT_LOG = 5;

    private final GameConfig config;
    private final SpriteLoader spriteLoader;
    private final EnemyFactory enemyFactory;
    private final CombatEngine combatEngine;
    private final PlayerTelemetry telemetry;
    private final BayesianEstimator bayesianEstimator;
    private final DifficultyController difficultyController;
    private final SaveManager saveManager;
    private final Random random;

    private GameState state = GameState.MAIN_MENU;
    private RenderMode renderMode;
    private Player player;
    private WorldMap worldMap;
    private Enemy activeEnemy;
    private EncounterTelemetry activeEncounterTelemetry;
    private EnemyIntent previousEnemyIntent;
    private CombatSubMenu combatSubMenu = CombatSubMenu.ROOT;
    private final Deque<String> combatLog = new ArrayDeque<>();
    private String statusBanner = "Welcome! Press [1] to start a new adventure.";
    private boolean running = true;
    private boolean dirty = true;

    public GameEngine(GameConfig config) {
        this(config, new Random());
    }

    public GameEngine(GameConfig config, Random random) {
        this.config = Objects.requireNonNull(config);
        this.random = Objects.requireNonNull(random);
        this.renderMode = config.getInitialRenderMode();
        this.spriteLoader = new SpriteLoader();
        this.enemyFactory = new EnemyFactory();
        this.combatEngine = new CombatEngine(random);
        this.telemetry = new PlayerTelemetry();
        this.bayesianEstimator = new BayesianEstimator(config);
        this.difficultyController = new DifficultyController(config);
        this.saveManager = new SaveManager(config.getSaveFilePath());
        this.player = new Player("Hero");
        this.worldMap = new WorldMap();
    }

    public boolean isRunning() { return running; }
    public boolean isDirty() { return dirty; }
    public void markDirty() { this.dirty = true; }
    public void clearDirty() { this.dirty = false; }
    public GameState getState() { return state; }
    public RenderMode getRenderMode() { return renderMode; }
    public Player getPlayer() { return player; }
    public Enemy getActiveEnemy() { return activeEnemy; }
    public BayesianEstimator getBayesianEstimator() { return bayesianEstimator; }
    public DifficultyController getDifficultyController() { return difficultyController; }
    public PlayerTelemetry getTelemetry() { return telemetry; }

    public void transitionTo(GameState next) {
        if (next == state) {
            return;
        }
        if (!state.canTransitionTo(next)) {
            throw new IllegalStateException("Invalid state transition: " + state + " -> " + next);
        }
        this.state = next;
        this.dirty = true;
    }

    public void handleInput(InputAction action) {
        if (action == null || action == InputAction.NONE) {
            return;
        }
        if (action == InputAction.QUIT) {
            this.running = false;
            return;
        }
        if (action == InputAction.TOGGLE_RENDER_MODE) {
            this.renderMode = renderMode.next();
            this.statusBanner = "Render mode: " + renderMode.getDisplayName();
            this.dirty = true;
            return;
        }
        if (action == InputAction.TOGGLE_DIFFICULTY_MODE) {
            GameConfig.DifficultyMode nextMode = difficultyController.cycleMode();
            this.statusBanner = "Difficulty mode: " + nextMode;
            this.dirty = true;
            return;
        }

        switch (state) {
            case MAIN_MENU -> handleMainMenuInput(action);
            case EXPLORATION -> handleExplorationInput(action);
            case COMBAT -> handleCombatInput(action);
            case INVENTORY -> handleInventoryInput(action);
            case VICTORY -> handleVictoryInput(action);
            case GAME_OVER -> handleGameOverInput(action);
        }
    }

    private void handleMainMenuInput(InputAction action) {
        switch (action) {
            case OPTION_1, CONFIRM -> {
                this.player = new Player("Hero");
                this.worldMap = new WorldMap();
                this.statusBanner = "Explore with WASD/Arrows. [+] Shrine heals, [E] & [,] trigger battles.";
                transitionTo(GameState.EXPLORATION);
            }
            case OPTION_2 -> {
                try {
                    if (saveManager.load(player, worldMap, bayesianEstimator, difficultyController)) {
                        this.statusBanner = "Loaded saved game successfully.";
                        transitionTo(GameState.EXPLORATION);
                    } else {
                        this.statusBanner = "No save file found. Press [1] to start a new game.";
                        dirty = true;
                    }
                } catch (IOException e) {
                    this.statusBanner = "Failed to load save: " + e.getMessage();
                    dirty = true;
                }
            }
            default -> {}
        }
    }

    private void handleExplorationInput(InputAction action) {
        int dx = 0;
        int dy = 0;
        switch (action) {
            case UP -> dy = -1;
            case DOWN -> dy = 1;
            case LEFT -> dx = -1;
            case RIGHT -> dx = 1;
            case OPEN_INVENTORY -> {
                transitionTo(GameState.INVENTORY);
                return;
            }
            case SAVE_GAME -> {
                try {
                    saveManager.save(player, worldMap, bayesianEstimator, difficultyController);
                    statusBanner = "Game saved successfully.";
                } catch (IOException e) {
                    statusBanner = "Save failed: " + e.getMessage();
                }
                dirty = true;
                return;
            }
            case CANCEL -> {
                transitionTo(GameState.MAIN_MENU);
                return;
            }
            default -> {
                return;
            }
        }

        if (worldMap.movePlayer(dx, dy)) {
            dirty = true;
            if (worldMap.isOnShrine()) {
                player.fullRestore();
                statusBanner = "Resting at the Healing Shrine restored HP & MP!";
            } else if (worldMap.triggersEncounter(random)) {
                beginEncounter(enemyFactory.createRandom(random));
            } else {
                statusBanner = "Exploring the dungeon... Press [I] Inventory, [V] Save, [M] Mode.";
            }
        }
    }

    public void beginEncounter(Enemy enemy) {
        this.activeEnemy = Objects.requireNonNull(enemy);
        DifficultyProfile profile = difficultyController.getCurrentProfile();
        profile.applyTo(activeEnemy);

        combatEngine.startEncounter(player, activeEnemy);
        this.activeEncounterTelemetry = new EncounterTelemetry(activeEnemy.getArchetypeId());
        this.previousEnemyIntent = null;
        this.combatSubMenu = CombatSubMenu.ROOT;
        this.combatLog.clear();
        pushLog(String.format("A wild %s appeared! (Diff %.2fx)", activeEnemy.getName(), profile.scalarLevel()));

        transitionTo(GameState.COMBAT);
        telemetry.markActionablePromptShown();
    }

    private void handleCombatInput(InputAction action) {
        if (combatSubMenu == CombatSubMenu.ROOT) {
            switch (action) {
                case OPTION_1 -> executePlayerCombatAction(CombatAction.attack());
                case OPTION_2 -> {
                    combatSubMenu = CombatSubMenu.ABILITIES;
                    dirty = true;
                }
                case OPTION_3 -> {
                    combatSubMenu = CombatSubMenu.ITEMS;
                    dirty = true;
                }
                case OPTION_4 -> executePlayerCombatAction(CombatAction.defend());
                case OPTION_5 -> executePlayerCombatAction(CombatAction.flee());
                default -> {}
            }
        } else if (combatSubMenu == CombatSubMenu.ABILITIES) {
            if (action == InputAction.CANCEL) {
                combatSubMenu = CombatSubMenu.ROOT;
                dirty = true;
                return;
            }
            int idx = optionIndex(action);
            List<Ability> abilities = player.getAbilities();
            if (idx >= 0 && idx < abilities.size()) {
                executePlayerCombatAction(CombatAction.ability(abilities.get(idx).getId()));
                combatSubMenu = CombatSubMenu.ROOT;
            }
        } else if (combatSubMenu == CombatSubMenu.ITEMS) {
            if (action == InputAction.CANCEL) {
                combatSubMenu = CombatSubMenu.ROOT;
                dirty = true;
                return;
            }
            int idx = optionIndex(action);
            List<Inventory.Slot> potions = player.getInventory().getConsumables();
            if (idx >= 0 && idx < potions.size()) {
                executePlayerCombatAction(CombatAction.item(potions.get(idx).item().getId()));
                combatSubMenu = CombatSubMenu.ROOT;
            }
        }
    }

    private void executePlayerCombatAction(CombatAction action) {
        long reactionMs = telemetry.consumeActionableReactionMs();
        CombatResult result = combatEngine.executeTurn(player, activeEnemy, action);

        for (String line : result.getLogEntries()) {
            pushLog(line);
        }

        if (result.getStatus() == CombatResult.Status.INVALID_ACTION) {
            dirty = true;
            telemetry.markActionablePromptShown();
            return;
        }

        activeEncounterTelemetry.recordActionableReactionMs(reactionMs);

        boolean enemyShifted = previousEnemyIntent != null
            && result.getEnemyIntent() != null
            && previousEnemyIntent != result.getEnemyIntent();
        boolean counterplayOpp = previousEnemyIntent != null && previousEnemyIntent.isDefensive();
        boolean counterplaySuccess = counterplayOpp && action.getType() == CombatActionType.ABILITY;
        boolean adaptedToShift = enemyShifted && action.getType() != CombatActionType.ATTACK;

        activeEncounterTelemetry.recordTurn(
            result.getPlayerActionType(),
            result.getDamageDealtByPlayer(),
            result.getDamageReceivedByPlayer(),
            result.isPlayerCriticalHit(),
            action.getType() == CombatActionType.DEFEND,
            result.isDefenseSucceeded(),
            result.isAbilityUsedEffective(),
            result.isIneffectiveAction(),
            counterplayOpp,
            counterplaySuccess,
            enemyShifted,
            adaptedToShift
        );
        previousEnemyIntent = result.getEnemyIntent();

        if (result.isEncounterOver()) {
            boolean victory = result.getStatus() == CombatResult.Status.PLAYER_VICTORY;
            boolean fled = result.getStatus() == CombatResult.Status.FLED;
            activeEncounterTelemetry.finish(victory, fled, player.getHpRatio(), player.getMpRatio());
            telemetry.recordEncounter(activeEncounterTelemetry);

            if (!fled) {
                bayesianEstimator.updateFromEncounter(activeEncounterTelemetry);
                difficultyController.update(bayesianEstimator.getCurrentModel());
            }

            if (victory) {
                statusBanner = "Victory! Press [Enter] to continue exploring.";
                transitionTo(GameState.VICTORY);
            } else if (fled) {
                statusBanner = "Escaped safely back to exploration.";
                transitionTo(GameState.EXPLORATION);
            } else {
                statusBanner = "Defeated... Press [1] to return to Main Menu.";
                transitionTo(GameState.GAME_OVER);
            }
        } else {
            dirty = true;
            telemetry.markActionablePromptShown();
        }
    }

    private void handleInventoryInput(InputAction action) {
        if (action == InputAction.CANCEL || action == InputAction.OPEN_INVENTORY) {
            transitionTo(GameState.EXPLORATION);
            return;
        }
        int idx = optionIndex(action);
        List<Inventory.Slot> potions = player.getInventory().getConsumables();
        if (idx >= 0 && idx < potions.size()) {
            Potion potion = (Potion) potions.get(idx).item();
            if (player.getInventory().removeItem(potion.getId(), 1)) {
                int hp = player.heal(potion.getHpRestore());
                int mp = player.restoreMp(potion.getMpRestore());
                statusBanner = String.format("Used %s (+%d HP, +%d MP).", potion.getName(), hp, mp);
                dirty = true;
            }
        }
    }

    private void handleVictoryInput(InputAction action) {
        if (action == InputAction.CONFIRM || action == InputAction.OPTION_1 || action == InputAction.CANCEL) {
            transitionTo(GameState.EXPLORATION);
        }
    }

    private void handleGameOverInput(InputAction action) {
        if (action == InputAction.CONFIRM || action == InputAction.OPTION_1 || action == InputAction.CANCEL) {
            transitionTo(GameState.MAIN_MENU);
        }
    }

    private static int optionIndex(InputAction action) {
        return switch (action) {
            case OPTION_1 -> 0;
            case OPTION_2 -> 1;
            case OPTION_3 -> 2;
            case OPTION_4 -> 3;
            case OPTION_5 -> 4;
            default -> -1;
        };
    }

    private void pushLog(String message) {
        combatLog.addLast(message);
        while (combatLog.size() > MAX_COMBAT_LOG) {
            combatLog.removeFirst();
        }
    }

    /**
     * Composes the active view into the decoupled ScreenBuffer.
     */
    public void renderToBuffer(ScreenBuffer buffer) {
        buffer.clear();
        switch (state) {
            case MAIN_MENU -> renderMainMenu(buffer);
            case EXPLORATION -> renderExploration(buffer);
            case COMBAT -> renderCombat(buffer);
            case INVENTORY -> renderInventory(buffer);
            case VICTORY -> renderSummaryScreen(buffer, "VICTORY!", ColorPalette.SUCCESS);
            case GAME_OVER -> renderSummaryScreen(buffer, "GAME OVER", ColorPalette.DANGER);
        }
    }

    private void renderMainMenu(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.drawBox(0, 0, w, h, "ADAPTIVE TERMINAL RPG (JAVA 21)", ColorPalette.BORDER);
        Sprite hero = spriteLoader.getOrLoadBuiltIn("hero");
        buffer.drawSprite(4, 3, hero, renderMode);

        int menuX = Math.min(26, Math.max(4, w / 3));
        buffer.drawText(menuX, 3, "BAYESIAN ADAPTIVE RPG", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX, 5, "[1] New Game", ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX, 6, "[2] Load Saved Game" + (saveManager.saveExists() ? " (Available)" : " (None)"),
            ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX, 7, "[M] Render Mode: " + renderMode.getDisplayName(),
            ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX, 8, "[F] Difficulty:  " + difficultyController.getMode(),
            ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX, 9, "[Q] Quit", ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
        buffer.drawText(2, h - 2, statusBanner, ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void renderExploration(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.drawBox(0, 0, w, h, "EXPLORATION - Lv." + player.getLevel(), ColorPalette.BORDER);

        // Top HUD
        buffer.drawText(2, 2, String.format("HP %d/%d", player.getHp(), player.getEffectiveMaxHp()),
            ColorPalette.HP_HIGH, ColorPalette.BG_DEFAULT);
        buffer.drawBar(14, 2, 16, player.getHp(), player.getEffectiveMaxHp(), ColorPalette.HP_HIGH, renderMode);

        buffer.drawText(32, 2, String.format("MP %d/%d", player.getMp(), player.getMaxMp()),
            ColorPalette.MP_BAR, ColorPalette.BG_DEFAULT);
        buffer.drawBar(43, 2, 12, player.getMp(), player.getMaxMp(), ColorPalette.MP_BAR, renderMode);

        buffer.drawText(58, 2, "Gold: " + player.getGold(), ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);

        // Map
        int mapX = 4;
        int mapY = 4;
        for (int y = 0; y < worldMap.getHeight(); y++) {
            for (int x = 0; x < worldMap.getWidth(); x++) {
                boolean isPlayer = (x == worldMap.getPlayerX() && y == worldMap.getPlayerY());
                char sym = isPlayer ? '@' : worldMap.getTile(x, y).getSymbol();
                TextColor fg = isPlayer ? ColorPalette.HIGHLIGHT : tileColor(worldMap.getTile(x, y));
                buffer.setCell(mapX + (x * 2), mapY + y, sym, fg, ColorPalette.BG_DEFAULT);
            }
        }

        // Analytics panel on right
        int panelX = Math.min(48, Math.max(26, w - 30));
        renderAnalyticsPanel(buffer, panelX, 4);

        buffer.drawText(2, h - 3, "[WASD/Arrows] Move  [I] Inventory  [V] Save  [M] Render  [F] Diff  [Q] Quit",
            ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        buffer.drawText(2, h - 2, statusBanner, ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void renderCombat(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.drawBox(0, 0, w, h, "COMBAT - Turn " + combatEngine.getTurnNumber(), ColorPalette.BORDER);

        Sprite heroSprite = spriteLoader.getOrLoadBuiltIn("hero");
        Sprite enemySprite = spriteLoader.getOrLoadBuiltIn(activeEnemy.getSpriteId());

        buffer.drawSprite(4, 2, heroSprite, renderMode);
        int enemyX = Math.max(28, w - 24);
        buffer.drawSprite(enemyX, 2, enemySprite, renderMode);

        // Player stats
        int statsY = 11;
        buffer.drawText(4, statsY, player.getName() + " (Lv." + player.getLevel() + ")",
            ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        buffer.drawText(4, statsY + 1, String.format("HP %3d/%3d ", player.getHp(), player.getEffectiveMaxHp()),
            ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawBar(16, statsY + 1, 14, player.getHp(), player.getEffectiveMaxHp(), hpColor(player.getHpRatio()), renderMode);
        buffer.drawText(4, statsY + 2, String.format("MP %3d/%3d ", player.getMp(), player.getMaxMp()),
            ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawBar(16, statsY + 2, 14, player.getMp(), player.getMaxMp(), ColorPalette.MP_BAR, renderMode);

        // Enemy stats
        buffer.drawText(enemyX, statsY, activeEnemy.getName(), ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
        buffer.drawText(enemyX, statsY + 1, String.format("HP %3d/%3d ", activeEnemy.getHp(), activeEnemy.getEffectiveMaxHp()),
            ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawBar(enemyX + 12, statsY + 1, 12, activeEnemy.getHp(), activeEnemy.getEffectiveMaxHp(),
            hpColor(activeEnemy.getHpRatio()), renderMode);

        // Action menu
        int menuY = Math.min(statsY + 4, h - 8);
        if (combatSubMenu == CombatSubMenu.ROOT) {
            buffer.drawText(4, menuY, "[1] Attack  [2] Ability  [3] Item  [4] Defend  [5] Flee",
                ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        } else if (combatSubMenu == CombatSubMenu.ABILITIES) {
            buffer.drawText(4, menuY, "Choose Ability ([Esc] Back):", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            List<Ability> abilities = player.getAbilities();
            for (int i = 0; i < abilities.size(); i++) {
                Ability a = abilities.get(i);
                String cd = a.isReady() ? "Ready" : ("CD:" + a.getRemainingCooldown());
                buffer.drawText(4, menuY + 1 + i,
                    String.format("[%d] %-12s (%d MP, %s)", i + 1, a.getName(), a.getMpCost(), cd),
                    ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            }
        } else {
            buffer.drawText(4, menuY, "Choose Item ([Esc] Back):", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            List<Inventory.Slot> potions = player.getInventory().getConsumables();
            if (potions.isEmpty()) {
                buffer.drawText(4, menuY + 1, "(No usable potions)", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            } else {
                for (int i = 0; i < potions.size(); i++) {
                    Inventory.Slot slot = potions.get(i);
                    buffer.drawText(4, menuY + 1 + i,
                        String.format("[%d] %s x%d", i + 1, slot.item().getName(), slot.quantity()),
                        ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
                }
            }
        }

        // Combat log
        int logStartY = Math.max(menuY + 2, h - 7);
        int row = logStartY;
        for (String entry : combatLog) {
            if (row >= h - 1) {
                break;
            }
            buffer.drawText(4, row++, "> " + entry, ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        }
    }

    private void renderInventory(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.drawBox(0, 0, w, h, "INVENTORY & EQUIPMENT", ColorPalette.BORDER);
        buffer.drawText(4, 2, "Weapon: " + player.getEquippedWeapon().getName()
            + " (ATK " + player.getEffectiveAttack() + ")", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        buffer.drawText(4, 3, "Armor:  " + player.getEquippedArmor().getName()
            + " (DEF " + player.getEffectiveDefense() + ")", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);

        buffer.drawText(4, 5, "Consumables (press number to use, [Esc/I] to return):",
            ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        List<Inventory.Slot> potions = player.getInventory().getConsumables();
        for (int i = 0; i < potions.size(); i++) {
            Inventory.Slot s = potions.get(i);
            buffer.drawText(4, 6 + i, String.format("[%d] %s x%d - %s",
                i + 1, s.item().getName(), s.quantity(), s.item().getDescription()),
                ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        }
        buffer.drawText(4, h - 2, statusBanner, ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void renderSummaryScreen(ScreenBuffer buffer, String heading, TextColor color) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.drawBox(0, 0, w, h, heading, color);
        buffer.drawText(4, 3, heading, color, ColorPalette.BG_DEFAULT);
        buffer.drawText(4, 5, statusBanner, ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        renderAnalyticsPanel(buffer, 4, 7);
        buffer.drawText(4, h - 2, "Press [Enter] or [1] to continue.", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void renderAnalyticsPanel(ScreenBuffer buffer, int x, int y) {
        PlayerSkillModel model = bayesianEstimator.getCurrentModel();
        DifficultyProfile profile = difficultyController.getCurrentProfile();
        buffer.drawText(x, y, "BAYESIAN SKILL MODEL", ColorPalette.BORDER, ColorPalette.BG_DEFAULT);
        buffer.drawText(x, y + 1, String.format("Beg: %4.1f%% Int: %4.1f%% Adv: %4.1f%%",
            model.probabilityOf(SkillLevel.BEGINNER) * 100.0,
            model.probabilityOf(SkillLevel.INTERMEDIATE) * 100.0,
            model.probabilityOf(SkillLevel.ADVANCED) * 100.0),
            ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawText(x, y + 2, String.format("Est: %-12s Conf: %4.0f%%",
            model.getMostLikelySkill(), model.getConfidence() * 100.0),
            ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        buffer.drawText(x, y + 3, String.format("Diff: %.2fx (%s)",
            profile.scalarLevel(), difficultyController.getMode()),
            ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
    }

    private static TextColor tileColor(WorldMap.Tile tile) {
        return switch (tile) {
            case WALL -> ColorPalette.BORDER;
            case TALL_GRASS -> ColorPalette.HP_HIGH;
            case SHRINE -> ColorPalette.MP_BAR;
            case ENEMY_CAMP -> ColorPalette.DANGER;
            case FLOOR -> ColorPalette.MUTED;
        };
    }

    private static TextColor hpColor(double ratio) {
        if (ratio >= 0.50) {
            return ColorPalette.HP_HIGH;
        }
        if (ratio >= 0.25) {
            return ColorPalette.HP_MID;
        }
        return ColorPalette.HP_LOW;
    }
}
