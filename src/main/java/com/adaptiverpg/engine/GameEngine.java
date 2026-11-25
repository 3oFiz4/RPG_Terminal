package com.adaptiverpg.engine;

import com.adaptiverpg.ai.EnemyIntent;
import com.adaptiverpg.analytics.BayesianEstimator;
import com.adaptiverpg.analytics.DifficultyController;
import com.adaptiverpg.analytics.DifficultyProfile;
import com.adaptiverpg.analytics.DifficultyTier;
import com.adaptiverpg.analytics.EncounterTelemetry;
import com.adaptiverpg.analytics.PlayerSkillModel;
import com.adaptiverpg.analytics.PlayerTelemetry;
import com.adaptiverpg.analytics.SkillLevel;
import com.adaptiverpg.audio.SoundManager;
import com.adaptiverpg.combat.Ability;
import com.adaptiverpg.combat.CombatAction;
import com.adaptiverpg.combat.CombatActionType;
import com.adaptiverpg.combat.CombatEngine;
import com.adaptiverpg.combat.CombatResult;
import com.adaptiverpg.entities.Enemy;
import com.adaptiverpg.entities.Player;
import com.adaptiverpg.entities.enemies.EnemyFactory;
import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.inventory.Armor;
import com.adaptiverpg.inventory.Inventory;
import com.adaptiverpg.inventory.Item;
import com.adaptiverpg.inventory.Potion;
import com.adaptiverpg.inventory.Weapon;
import com.adaptiverpg.renderer.ColorPalette;
import com.adaptiverpg.renderer.RenderMode;
import com.adaptiverpg.renderer.ScreenBuffer;
import com.adaptiverpg.renderer.Sprite;
import com.adaptiverpg.renderer.SpriteLoader;
import com.googlecode.lanterna.TextColor;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/**
 * Coordinates game state transitions, multi-stage exploration, boss progression,
 * combat sessions, Bayesian telemetry hooks, sound cues, visual effects, and
 * high-detail UI composition onto ScreenBuffer without coupling to Lanterna directly.
 */
public final class GameEngine {

    private enum CombatSubMenu {
        ROOT,
        ABILITIES,
        ITEMS
    }

    /**
     * Mutable transient animation and interactive prompt state rendered in combat.
     */
    public static final class CombatVisualState {
        private int heroOffsetX;
        private int enemyOffsetX;
        private TextColor heroFlash;
        private TextColor enemyFlash;
        private String projectileText;
        private double projectileProgress;
        private TextColor projectileColor = ColorPalette.HIGHLIGHT;
        private String heroPopup;
        private TextColor heroPopupColor = ColorPalette.DANGER;
        private String enemyPopup;
        private TextColor enemyPopupColor = ColorPalette.HIGHLIGHT;
        private boolean timingBarActive;
        private double timingCursor;
        private double timingTargetCenter = 0.5;
        private double timingYellowHalfWidth = 0.11;
        private int timingStage = 1;
        private int timingTotalStages = 1;
        private int[] timingStageResults = new int[0]; // 0 = pending, 1 = yellow hit, -1 = miss
        private String timingLabel = "STRIKE TIMING! Match the YELLOW bar!";
        private boolean parryWindowActive;
        private double parryProgress;
        private double parryTargetCenter = 0.55;
        private double parryYellowHalfWidth = 0.12;
        private String parryPrompt = "INCOMING ATTACK! Press [SPACE] on YELLOW!";
        private boolean enemySliderActive;
        private double enemySliderCursor;
        private double enemySliderTargetCenter = 0.50;
        private double enemySliderYellowHalfWidth = 0.11;
        private String enemySliderTitle = "ENEMY SLIDER!";
        private String enemySliderStatus = "";

        public void reset() {
            this.heroOffsetX = 0;
            this.enemyOffsetX = 0;
            this.heroFlash = null;
            this.enemyFlash = null;
            this.projectileText = null;
            this.projectileProgress = 0.0;
            this.heroPopup = null;
            this.enemyPopup = null;
            this.timingBarActive = false;
            this.timingCursor = 0.5;
            this.timingTargetCenter = 0.5;
            this.timingYellowHalfWidth = 0.11;
            this.timingStage = 1;
            this.timingTotalStages = 1;
            this.timingStageResults = new int[0];
            this.parryWindowActive = false;
            this.parryProgress = 0.0;
            this.parryTargetCenter = 0.55;
            this.parryYellowHalfWidth = 0.12;
            this.enemySliderActive = false;
            this.enemySliderCursor = 0.0;
            this.enemySliderTargetCenter = 0.50;
            this.enemySliderYellowHalfWidth = 0.11;
            this.enemySliderStatus = "";
        }

        public void setHeroOffsetX(int offset) { this.heroOffsetX = offset; }
        public void setEnemyOffsetX(int offset) { this.enemyOffsetX = offset; }
        public void setHeroFlash(TextColor color) { this.heroFlash = color; }
        public void setEnemyFlash(TextColor color) { this.enemyFlash = color; }
        public void setProjectile(String text, double progress, TextColor color) {
            this.projectileText = text;
            this.projectileProgress = progress;
            this.projectileColor = color != null ? color : ColorPalette.HIGHLIGHT;
        }
        public void clearProjectile() { this.projectileText = null; }
        public void setHeroPopup(String text, TextColor color) {
            this.heroPopup = text;
            this.heroPopupColor = color != null ? color : ColorPalette.DANGER;
        }
        public void setEnemyPopup(String text, TextColor color) {
            this.enemyPopup = text;
            this.enemyPopupColor = color != null ? color : ColorPalette.HIGHLIGHT;
        }
        public void setTimingBar(boolean active, double cursor, String label) {
            setTimingBar(active, cursor, 0.5, 0.11, 1, 1, null, label);
        }
        public void setTimingBar(
            boolean active,
            double cursor,
            double targetCenter,
            double yellowHalfWidth,
            int stage,
            int totalStages,
            int[] stageResults,
            String label
        ) {
            this.timingBarActive = active;
            this.timingCursor = Math.max(0.0, Math.min(1.0, cursor));
            this.timingTargetCenter = Math.max(0.15, Math.min(0.85, targetCenter));
            this.timingYellowHalfWidth = Math.max(0.05, Math.min(0.25, yellowHalfWidth));
            this.timingStage = Math.max(1, stage);
            this.timingTotalStages = Math.max(1, totalStages);
            this.timingStageResults = stageResults != null ? stageResults.clone() : new int[0];
            if (label != null) {
                this.timingLabel = label;
            }
        }
        public void setParryWindow(boolean active, double progress, String prompt) {
            setParryWindow(active, progress, 0.55, 0.12, prompt);
        }
        public void setParryWindow(
            boolean active,
            double progress,
            double targetCenter,
            double yellowHalfWidth,
            String prompt
        ) {
            this.parryWindowActive = active;
            this.parryProgress = Math.max(0.0, Math.min(1.0, progress));
            this.parryTargetCenter = Math.max(0.20, Math.min(0.85, targetCenter));
            this.parryYellowHalfWidth = Math.max(0.05, Math.min(0.25, yellowHalfWidth));
            if (prompt != null) {
                this.parryPrompt = prompt;
            }
        }
        public void setEnemySlider(
            boolean active,
            double cursor,
            double targetCenter,
            double yellowHalfWidth,
            String title,
            String status
        ) {
            this.enemySliderActive = active;
            this.enemySliderCursor = Math.max(0.0, Math.min(1.0, cursor));
            this.enemySliderTargetCenter = Math.max(0.15, Math.min(0.85, targetCenter));
            this.enemySliderYellowHalfWidth = Math.max(0.05, Math.min(0.25, yellowHalfWidth));
            if (title != null) {
                this.enemySliderTitle = title;
            }
            this.enemySliderStatus = status != null ? status : "";
        }
    }

    private static final int MAX_COMBAT_LOG = 7;

    private final GameConfig config;
    private final SpriteLoader spriteLoader;
    private final EnemyFactory enemyFactory;
    private final CombatEngine combatEngine;
    private final PlayerTelemetry telemetry;
    private final BayesianEstimator bayesianEstimator;
    private final DifficultyController difficultyController;
    private final SaveManager saveManager;
    private final SoundManager soundManager;
    private final Random random;
    private final CombatVisualState combatVisual = new CombatVisualState();

    private GameState state = GameState.MAIN_MENU;
    private RenderMode renderMode;
    private Player player;
    private WorldMap worldMap;
    private Enemy activeEnemy;
    private EncounterTelemetry activeEncounterTelemetry;
    private EnemyIntent previousEnemyIntent;
    private CombatSubMenu combatSubMenu = CombatSubMenu.ROOT;
    private final Deque<String> combatLog = new ArrayDeque<>();
    private String statusBanner = "Welcome! Press [1] to begin your mythic journey.";
    private boolean running = true;
    private boolean dirty = true;
    private boolean labyrinthConquered = false;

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
        this.soundManager = new SoundManager(config.isSoundEnabled());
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
    public WorldMap getWorldMap() { return worldMap; }
    public Enemy getActiveEnemy() { return activeEnemy; }
    public BayesianEstimator getBayesianEstimator() { return bayesianEstimator; }
    public DifficultyController getDifficultyController() { return difficultyController; }
    public PlayerTelemetry getTelemetry() { return telemetry; }
    public SoundManager getSoundManager() { return soundManager; }
    public CombatVisualState getCombatVisual() { return combatVisual; }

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
            soundManager.playMenuSelect();
            this.dirty = true;
            return;
        }
        if (action == InputAction.TOGGLE_DIFFICULTY_MODE) {
            GameConfig.DifficultyMode nextMode = difficultyController.cycleMode();
            this.statusBanner = "Difficulty mode: " + nextMode + " (" + difficultyController.getCurrentProfile().getTier().getDisplayName() + ")";
            soundManager.playMenuSelect();
            this.dirty = true;
            return;
        }
        if (action == InputAction.TOGGLE_SOUND) {
            boolean on = soundManager.toggle();
            this.statusBanner = "Sound effects: " + (on ? "ON" : "OFF");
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

    public CombatAction resolveTimedOffensiveAction(InputAction action) {
        if (state != GameState.COMBAT || action == null) {
            return null;
        }
        if (combatSubMenu == CombatSubMenu.ROOT && action == InputAction.OPTION_1) {
            CombatAction atk = CombatAction.attack();
            return combatEngine.validateAction(player, activeEnemy, atk).isEmpty() ? atk : null;
        }
        if (combatSubMenu == CombatSubMenu.ABILITIES) {
            int idx = optionIndex(action);
            List<Ability> abilities = player.getAbilities();
            if (idx >= 0 && idx < abilities.size()) {
                Ability ability = abilities.get(idx);
                if (ability.getTargetType() == Ability.TargetType.ENEMY) {
                    CombatAction candidate = CombatAction.ability(ability.getId());
                    if (combatEngine.validateAction(player, activeEnemy, candidate).isEmpty()) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    public void closeCombatSubMenu() {
        this.combatSubMenu = CombatSubMenu.ROOT;
        this.dirty = true;
    }

    public long consumeCombatReactionMs() {
        return telemetry.consumeActionableReactionMs();
    }

    public void recordInteractiveSliderOutcome(int hits, int totalStages) {
        if (activeEncounterTelemetry != null) {
            activeEncounterTelemetry.recordSliderOutcome(hits, totalStages);
        }
    }

    public CombatEngine.PlayerPhaseOutcome executeInteractivePlayerPhase(
        CombatAction action,
        double timingMultiplier,
        boolean guaranteedCrit
    ) {
        return executeInteractivePlayerPhase(action, timingMultiplier, guaranteedCrit, false);
    }

    public CombatEngine.PlayerPhaseOutcome executeInteractivePlayerPhase(
        CombatAction action,
        double timingMultiplier,
        boolean guaranteedCrit,
        boolean enemyParried
    ) {
        return combatEngine.executePlayerPhase(player, activeEnemy, action, timingMultiplier, guaranteedCrit, enemyParried);
    }

    public CombatResult executeInteractiveEnemyPhase(
        CombatEngine.PlayerPhaseOutcome playerPhase,
        boolean parried
    ) {
        return executeInteractiveEnemyPhase(playerPhase, parried, 1.0, false);
    }

    public CombatResult executeInteractiveEnemyPhase(
        CombatEngine.PlayerPhaseOutcome playerPhase,
        boolean parried,
        double enemyTimingMultiplier,
        boolean enemyPerfect
    ) {
        return combatEngine.executeEnemyPhase(player, activeEnemy, playerPhase, parried, enemyTimingMultiplier, enemyPerfect);
    }

    public void finalizeInteractiveTurn(CombatAction action, CombatResult result, long reactionMs) {
        for (String line : result.getLogEntries()) {
            pushLog(line);
        }
        if (result.getStatus() == CombatResult.Status.INVALID_ACTION) {
            dirty = true;
            telemetry.markActionablePromptShown();
            return;
        }
        recordTurnAndHandleEnd(action, result, reactionMs);
    }

    private void handleMainMenuInput(InputAction action) {
        switch (action) {
            case OPTION_1, CONFIRM -> {
                soundManager.playMenuSelect();
                this.player = new Player("Hero");
                this.worldMap = new WorldMap();
                this.labyrinthConquered = false;
                this.statusBanner = "Explore with WASD/Arrows. [B] Bosses, [>] Portal to Stage 2, [X] Minotaur!";
                transitionTo(GameState.EXPLORATION);
            }
            case OPTION_2 -> {
                soundManager.playMenuSelect();
                try {
                    if (saveManager.load(player, worldMap, bayesianEstimator, difficultyController)) {
                        this.statusBanner = "Loaded saved game (" + worldMap.getStageName() + ").";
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
                soundManager.playMenuSelect();
                transitionTo(GameState.INVENTORY);
                return;
            }
            case SAVE_GAME -> {
                try {
                    saveManager.save(player, worldMap, bayesianEstimator, difficultyController);
                    soundManager.playHeal();
                    statusBanner = "Game saved successfully.";
                } catch (IOException e) {
                    statusBanner = "Save failed: " + e.getMessage();
                }
                dirty = true;
                return;
            }
            case CANCEL -> {
                soundManager.playMenuSelect();
                transitionTo(GameState.MAIN_MENU);
                return;
            }
            default -> {
                return;
            }
        }

        if (worldMap.movePlayer(dx, dy)) {
            dirty = true;
            Optional<String> bossId = worldMap.getBossIdAtCurrentTile();
            if (worldMap.tryUsePortal()) {
                soundManager.playEncounter();
                statusBanner = worldMap.getCurrentStage() == 1
                    ? "Entered STAGE 2: Tartarus Labyrinth! Hunt Hydra, Chimera, Cyclops & the Minotaur [X]!"
                    : "Returned to STAGE 1: Verdant Pixel Meadow.";
            } else if (bossId.isPresent()) {
                soundManager.playEncounter();
                beginEncounter(enemyFactory.createBoss(bossId.get()));
            } else if (worldMap.isOnShrine()) {
                player.fullRestore();
                soundManager.playHeal();
                statusBanner = "Resting at the Healing Shrine restored full HP & MP!";
            } else if (worldMap.collectTreasureIfPresent()) {
                grantChestLoot();
            } else if (worldMap.triggersEncounter(random)) {
                soundManager.playEncounter();
                beginEncounter(enemyFactory.createRandom(random));
            } else {
                soundManager.playStep();
                statusBanner = worldMap.getStageName() + " | [I] Inventory  [V] Save  [M] Mode  [N] Sound";
            }
        }
    }

    private void grantChestLoot() {
        DifficultyProfile profile = difficultyController.getCurrentProfile();
        DifficultyTier tier = profile.getTier();
        double scale = profile.scalarLevel();

        int baseGold = 30 + random.nextInt(25);
        int bonusGold = (int) Math.round(baseGold * scale) + (worldMap.getCurrentStage() * 20);
        int bonusXp = (int) Math.round((20 + worldMap.getCurrentStage() * 15) * scale);
        player.grantRewards(bonusXp, bonusGold);

        StringBuilder rewardDesc = new StringBuilder();
        rewardDesc.append("Chest [").append(tier.getDisplayName()).append("]! +")
            .append(bonusGold).append(" Gold, +").append(bonusXp).append(" XP");

        Potion primaryPotion = switch (tier) {
            case NOOB, AMATEUR -> random.nextBoolean() ? Potion.healthPotion() : Potion.manaPotion();
            case SKILLED, PRO -> random.nextBoolean() ? Potion.greaterHealthPotion() : Potion.elixirOfClarity();
            case ADVANCED, EXTREME -> random.nextBoolean() ? Potion.elixirOfClarity() : Potion.heroicDraught();
            case DEMONIC, APOLLYON -> Potion.heroicDraught();
        };
        player.getInventory().addItem(primaryPotion, 1);
        rewardDesc.append(", +").append(primaryPotion.getName());

        if (tier.ordinal() >= DifficultyTier.PRO.ordinal()) {
            Potion bonusPot = Potion.elixirOfClarity();
            player.getInventory().addItem(bonusPot, 1);
            rewardDesc.append(" & ").append(bonusPot.getName());
        }

        // Difficulty-scaled rare gear drops
        if (tier == DifficultyTier.APOLLYON) {
            if (player.getInventory().getQuantity("mythril_fang") == 0 && !"mythril_fang".equals(player.getEquippedWeapon().getId())) {
                player.getInventory().addItem(Weapon.mythrilFang(), 1);
                rewardDesc.append(" + Mythril Fang!");
            } else if (player.getInventory().getQuantity("minotaur_aegis") == 0 && !"minotaur_aegis".equals(player.getEquippedArmor().getId())) {
                player.getInventory().addItem(Armor.minotaurAegis(), 1);
                rewardDesc.append(" + Minotaur Aegis!");
            }
        } else if (tier.ordinal() >= DifficultyTier.EXTREME.ordinal()) {
            if (player.getInventory().getQuantity("aegis_spear") == 0 && !"aegis_spear".equals(player.getEquippedWeapon().getId())) {
                player.getInventory().addItem(Weapon.aegisSpear(), 1);
                rewardDesc.append(" + Aegis Spear!");
            } else if (player.getInventory().getQuantity("obsidian_mail") == 0 && !"obsidian_mail".equals(player.getEquippedArmor().getId())) {
                player.getInventory().addItem(Armor.obsidianMail(), 1);
                rewardDesc.append(" + Obsidian Mail!");
            }
        } else if (tier.ordinal() >= DifficultyTier.PRO.ordinal()) {
            if (player.getInventory().getQuantity("runic_greatsword") == 0 && !"runic_greatsword".equals(player.getEquippedWeapon().getId())) {
                player.getInventory().addItem(Weapon.runicGreatsword(), 1);
                rewardDesc.append(" + Runic Greatsword!");
            } else if (player.getInventory().getQuantity("obsidian_mail") == 0 && !"obsidian_mail".equals(player.getEquippedArmor().getId())) {
                player.getInventory().addItem(Armor.obsidianMail(), 1);
                rewardDesc.append(" + Obsidian Mail!");
            }
        } else if (tier.ordinal() >= DifficultyTier.SKILLED.ordinal()) {
            if (worldMap.getCurrentStage() == 0 && player.getInventory().getQuantity("steel_blade") == 0) {
                player.getInventory().addItem(Weapon.steelBlade(), 1);
                rewardDesc.append(" + Steel Blade!");
            } else if (worldMap.getCurrentStage() == 1 && player.getInventory().getQuantity("knight_plate") == 0) {
                player.getInventory().addItem(Armor.knightPlate(), 1);
                rewardDesc.append(" + Knight Plate!");
            }
        }

        if (tier.ordinal() >= DifficultyTier.ADVANCED.ordinal()) {
            player.heal(20);
            player.restoreMp(15);
            rewardDesc.append(" (+20 HP/+15 MP)");
        }

        soundManager.playLevelUp();
        statusBanner = rewardDesc.toString();
    }

    public void beginEncounter(Enemy enemy) {
        this.activeEnemy = Objects.requireNonNull(enemy);
        DifficultyProfile profile = difficultyController.getCurrentProfile();
        profile.applyTo(activeEnemy);

        combatEngine.startEncounter(player, activeEnemy);
        this.activeEncounterTelemetry = new EncounterTelemetry(activeEnemy.getArchetypeId());
        this.previousEnemyIntent = null;
        this.combatSubMenu = CombatSubMenu.ROOT;
        this.combatVisual.reset();
        this.combatLog.clear();
        String tierName = profile.getTier().getDisplayName();
        if (activeEnemy.isBoss()) {
            pushLog(String.format("MYTHICAL BOSS: %s (%s) blocks your path! [%s %.2fx]",
                activeEnemy.getName(), activeEnemy.getTitle(), tierName, profile.scalarLevel()));
        } else {
            pushLog(String.format("A wild %s appeared! [%s %.2fx]", activeEnemy.getName(), tierName, profile.scalarLevel()));
        }

        transitionTo(GameState.COMBAT);
        telemetry.markActionablePromptShown();
    }

    private void handleCombatInput(InputAction action) {
        if (combatSubMenu == CombatSubMenu.ROOT) {
            switch (action) {
                case OPTION_1 -> executePlayerCombatAction(CombatAction.attack());
                case OPTION_2 -> {
                    soundManager.playMenuSelect();
                    combatSubMenu = CombatSubMenu.ABILITIES;
                    dirty = true;
                }
                case OPTION_3 -> {
                    soundManager.playMenuSelect();
                    combatSubMenu = CombatSubMenu.ITEMS;
                    dirty = true;
                }
                case OPTION_4 -> executePlayerCombatAction(CombatAction.defend());
                case OPTION_5 -> executePlayerCombatAction(CombatAction.flee());
                default -> {}
            }
        } else if (combatSubMenu == CombatSubMenu.ABILITIES) {
            if (action == InputAction.CANCEL) {
                soundManager.playMenuSelect();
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
                soundManager.playMenuSelect();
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
        int levelBefore = player.getLevel();
        CombatResult result = combatEngine.executeTurn(player, activeEnemy, action);

        for (String line : result.getLogEntries()) {
            pushLog(line);
        }

        if (result.getStatus() == CombatResult.Status.INVALID_ACTION) {
            dirty = true;
            telemetry.markActionablePromptShown();
            return;
        }

        if (action.getType() == CombatActionType.ITEM) {
            soundManager.playHeal();
        } else if (action.getType() == CombatActionType.DEFEND
            || (action.getType() == CombatActionType.ABILITY && "shield".equals(action.getAbilityId()))) {
            soundManager.playShield();
        } else if (action.getType() == CombatActionType.ATTACK || action.getType() == CombatActionType.ABILITY) {
            soundManager.playSlash(result.isPlayerCriticalHit());
        }

        if (player.getLevel() > levelBefore) {
            soundManager.playLevelUp();
            pushLog("LEVEL UP! Hero reached Lv." + player.getLevel() + "! HP & MP restored!");
        }

        recordTurnAndHandleEnd(action, result, reactionMs);
    }

    private void recordTurnAndHandleEnd(CombatAction action, CombatResult result, long reactionMs) {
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
        boolean wasEnemyDefending = previousEnemyIntent != null && previousEnemyIntent.isDefensive();
        activeEncounterTelemetry.recordDecisionContext(
            result.getPlayerActionType(),
            result.isIneffectiveAction(),
            wasEnemyDefending,
            player.getHpRatio()
        );
        previousEnemyIntent = result.getEnemyIntent();

        if (result.isEncounterOver()) {
            boolean victory = result.getStatus() == CombatResult.Status.PLAYER_VICTORY;
            boolean fled = result.getStatus() == CombatResult.Status.FLED;
            activeEncounterTelemetry.finish(victory, fled, player.getHpRatio(), player.getMpRatio());
            telemetry.recordEncounter(activeEncounterTelemetry);

            if (!fled) {
                bayesianEstimator.updateFromEncounter(activeEncounterTelemetry);
                difficultyController.update(bayesianEstimator.getCurrentModel(), victory, player.getHpRatio());
            }

            if (victory) {
                String bossLootMsg = handleBossVictoryDrops();
                soundManager.playVictory();
                if ("minotaur".equals(activeEnemy.getArchetypeId())) {
                    labyrinthConquered = true;
                    statusBanner = "LEGENDARY VICTORY! Minotaur defeated! The Tartarus Labyrinth is yours!" + bossLootMsg;
                } else {
                    statusBanner = "Victory over " + activeEnemy.getName() + "!" + bossLootMsg + " Press [Enter] to continue.";
                }
                transitionTo(GameState.VICTORY);
            } else if (fled) {
                statusBanner = "Escaped safely back to exploration.";
                transitionTo(GameState.EXPLORATION);
            } else {
                soundManager.playGameOver();
                statusBanner = "Defeated by " + activeEnemy.getName() + "... Press [1] or [Enter] to return to Main Menu.";
                transitionTo(GameState.GAME_OVER);
            }
        } else {
            dirty = true;
            telemetry.markActionablePromptShown();
        }
    }

    private String handleBossVictoryDrops() {
        if (activeEnemy == null || !activeEnemy.isBoss()) {
            return "";
        }
        worldMap.clearCurrentBossTile();
        return switch (activeEnemy.getArchetypeId()) {
            case "cerberus" -> {
                player.getInventory().addItem(Weapon.steelBlade(), 1);
                player.getInventory().addItem(Potion.greaterHealthPotion(), 1);
                yield " Loot: Steel Blade & Greater HP Potion!";
            }
            case "medusa" -> {
                player.getInventory().addItem(Armor.knightPlate(), 1);
                player.getInventory().addItem(Potion.elixirOfClarity(), 1);
                yield " Loot: Knight Plate & Elixir of Clarity!";
            }
            case "hydra" -> {
                player.getInventory().addItem(Weapon.runicGreatsword(), 1);
                player.getInventory().addItem(Potion.greaterHealthPotion(), 1);
                yield " Loot: Runic Greatsword & Greater HP Potion!";
            }
            case "chimera" -> {
                player.getInventory().addItem(Armor.obsidianMail(), 1);
                player.getInventory().addItem(Potion.elixirOfClarity(), 1);
                yield " Loot: Obsidian Mail & Elixir of Clarity!";
            }
            case "cyclops" -> {
                player.getInventory().addItem(Weapon.aegisSpear(), 1);
                player.getInventory().addItem(Potion.heroicDraught(), 1);
                yield " Loot: Aegis Spear & Heroic Draught!";
            }
            case "minotaur" -> {
                player.getInventory().addItem(Weapon.mythrilFang(), 1);
                player.getInventory().addItem(Armor.minotaurAegis(), 1);
                yield " Loot: Mythril Fang & Minotaur Aegis!";
            }
            default -> "";
        };
    }

    private void handleInventoryInput(InputAction action) {
        if (action == InputAction.CANCEL || action == InputAction.OPEN_INVENTORY) {
            soundManager.playMenuSelect();
            transitionTo(GameState.EXPLORATION);
            return;
        }
        int idx = optionIndex(action);
        if (idx < 0) {
            return;
        }
        List<Inventory.Slot> potions = player.getInventory().getConsumables();
        if (idx < potions.size()) {
            Potion potion = (Potion) potions.get(idx).item();
            if (player.getInventory().removeItem(potion.getId(), 1)) {
                int hp = player.heal(potion.getHpRestore());
                int mp = player.restoreMp(potion.getMpRestore());
                soundManager.playHeal();
                statusBanner = String.format("Used %s (+%d HP, +%d MP).", potion.getName(), hp, mp);
                dirty = true;
            }
            return;
        }
        int gearIdx = idx - potions.size();
        List<Inventory.Slot> gear = player.getInventory().getGearItems();
        if (gearIdx >= 0 && gearIdx < gear.size()) {
            Item item = gear.get(gearIdx).item();
            if (item instanceof Weapon wpn) {
                player.getInventory().addItem(player.getEquippedWeapon(), 1);
                player.getInventory().removeItem(wpn.getId(), 1);
                player.equipWeapon(wpn);
                soundManager.playSlash(false);
                statusBanner = "Equipped weapon: " + wpn.getName() + "!";
                dirty = true;
            } else if (item instanceof Armor arm) {
                player.getInventory().addItem(player.getEquippedArmor(), 1);
                player.getInventory().removeItem(arm.getId(), 1);
                player.equipArmor(arm);
                soundManager.playShield();
                statusBanner = "Equipped armor: " + arm.getName() + "!";
                dirty = true;
            }
        }
    }

    private void handleVictoryInput(InputAction action) {
        if (action == InputAction.CONFIRM || action == InputAction.OPTION_1 || action == InputAction.CANCEL) {
            soundManager.playMenuSelect();
            transitionTo(GameState.EXPLORATION);
        }
    }

    private void handleGameOverInput(InputAction action) {
        if (action == InputAction.CONFIRM || action == InputAction.OPTION_1 || action == InputAction.CANCEL) {
            soundManager.playMenuSelect();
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
            case OPTION_6 -> 5;
            case OPTION_7 -> 6;
            case OPTION_8 -> 7;
            case OPTION_9 -> 8;
            default -> -1;
        };
    }

    public void pushLog(String message) {
        combatLog.addLast(message);
        while (combatLog.size() > MAX_COMBAT_LOG) {
            combatLog.removeFirst();
        }
    }

    public void renderToBuffer(ScreenBuffer buffer) {
        buffer.clear();
        switch (state) {
            case MAIN_MENU -> renderMainMenu(buffer);
            case EXPLORATION -> renderExploration(buffer);
            case COMBAT -> renderCombat(buffer);
            case INVENTORY -> renderInventory(buffer);
            case VICTORY -> renderSummaryScreen(buffer, labyrinthConquered ? "LABYRINTH CONQUERED!" : "VICTORY!", ColorPalette.SUCCESS);
            case GAME_OVER -> renderSummaryScreen(buffer, "GAME OVER", ColorPalette.DANGER);
        }
    }

    private void renderMainMenu(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.drawStyledBox(0, 0, w, h, "ADAPTIVE TERMINAL RPG - MYTHIC LABYRINTH (JAVA 21)", ColorPalette.BORDER, renderMode);

        int grassTop = Math.max(14, h - 12);
        renderBattleLandscape(buffer, 1, 2, w - 2, grassTop, h - 3, 0);

        Sprite hero = spriteLoader.getOrLoadBuiltIn("hero");
        Sprite minotaur = spriteLoader.getOrLoadBuiltIn("minotaur");

        int spriteHeight = renderMode == RenderMode.HALF_BLOCKS ? (hero.getHeight() + 1) / 2 : hero.getHeight();
        int heroX = Math.max(4, w >= 110 ? 8 : 3);
        int heroY = Math.max(4, grassTop - spriteHeight + 2);
        buffer.drawSprite(heroX, heroY, hero, renderMode);

        if (w >= 110) {
            int bossCols = renderMode == RenderMode.COLORED_BLOCKS ? minotaur.getWidth() * 2 : minotaur.getWidth();
            int bossH = renderMode == RenderMode.HALF_BLOCKS ? (minotaur.getHeight() + 1) / 2 : minotaur.getHeight();
            int bossX = Math.max(heroX + 42, w - bossCols - 8);
            int bossY = Math.max(3, grassTop - bossH + 2);
            buffer.drawSprite(bossX, bossY, minotaur, renderMode);
        }

        int menuW = Math.min(58, Math.max(38, w - 12));
        int menuX = w >= 110 ? (w - menuW) / 2 : Math.max(24, w / 3);
        int menuY = 3;
        if (w >= 110) {
            buffer.drawTextCentered(2, "=== ADAPTIVE TERMINAL RPG: MYTHIC LABYRINTH ===", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            buffer.drawTextCentered(3, "2 Stages  |  6 Mythical Bosses  |  Timed Strikes & Parries  |  8-Tier AI", ColorPalette.BORDER, ColorPalette.BG_DEFAULT);
            menuY = 5;
        } else {
            buffer.drawText(menuX, 3, "BAYESIAN ADAPTIVE RPG", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        }

        DifficultyTier tier = difficultyController.getCurrentProfile().getTier();
        boolean ascii = renderMode == RenderMode.PLAIN_ASCII;
        int boxH = 11;
        buffer.fillRect(menuX, menuY, menuW, boxH, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(menuX, menuY, menuW, boxH, (ascii ? "MAIN MENU" : "\uF11B  MAIN MENU"), ColorPalette.HIGHLIGHT, renderMode);
        buffer.drawText(menuX + 3, menuY + 2, "[1] " + (ascii ? "" : "\uF521 ") + "New Adventure", ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX + 3, menuY + 3, "[2] " + (ascii ? "" : "\uF290 ") + "Load Saved Game" + (saveManager.saveExists() ? " (Available)" : " (None)"),
            ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX + 3, menuY + 4, "[M] Render Mode : " + renderMode.getDisplayName(),
            ColorPalette.BORDER, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX + 3, menuY + 5, "[F] Difficulty  : " + difficultyController.getMode(),
            tierColor(tier), ColorPalette.BG_DEFAULT);
        buffer.drawPill(menuX + menuW - tier.getDisplayName().length() - 6, menuY + 5,
            " " + tier.getDisplayName().toUpperCase() + " ", ColorPalette.BG_DEFAULT, tierColor(tier), renderMode);
        buffer.drawText(menuX + 3, menuY + 6, "[N] " + (ascii ? "" : (soundManager.isEnabled() ? "\uF028 " : "\uF026 "))
            + "Sound SFX   : " + (soundManager.isEnabled() ? "ON" : "OFF"),
            ColorPalette.SUCCESS, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX + 3, menuY + 8, "[Q] Quit", ColorPalette.DANGER, ColorPalette.BG_DEFAULT);

        buffer.drawText(2, h - 2, statusBanner, ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void renderExploration(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.drawStyledBox(0, 0, w, h, worldMap.getStageName() + " (Hero Lv." + player.getLevel() + ")", ColorPalette.BORDER, renderMode);

        // Top HUD with Nerd Font icons & Powerline tier pill
        boolean ascii = renderMode == RenderMode.PLAIN_ASCII;
        String hpIcon = ascii ? "HP" : "\uF004 HP";
        String mpIcon = ascii ? "MP" : "\uF0E7 MP";
        String goldIcon = ascii ? "Gold:" : "\uF219";
        String sfxIcon = ascii ? "SFX:" : (soundManager.isEnabled() ? "\uF028" : "\uF026");

        buffer.drawText(3, 2, String.format("%s %3d/%3d", hpIcon, player.getHp(), player.getEffectiveMaxHp()),
            ColorPalette.HP_HIGH, ColorPalette.BG_DEFAULT);
        buffer.drawBar(17, 2, 16, player.getHp(), player.getEffectiveMaxHp(), hpColor(player.getHpRatio()), renderMode);

        buffer.drawText(36, 2, String.format("%s %2d/%2d", mpIcon, player.getMp(), player.getMaxMp()),
            ColorPalette.MP_BAR, ColorPalette.BG_DEFAULT);
        buffer.drawBar(48, 2, 12, player.getMp(), player.getMaxMp(), ColorPalette.MP_BAR, renderMode);

        buffer.drawText(63, 2, "XP " + player.getExperience() + "/" + (player.getLevel() * 60),
            ColorPalette.BORDER, ColorPalette.BG_DEFAULT);
        buffer.drawText(77, 2, goldIcon + " " + player.getGold(), ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        if (w >= 112) {
            DifficultyProfile prof = difficultyController.getCurrentProfile();
            String pillText = " " + prof.getTier().getDisplayName().toUpperCase() + String.format(" %.2fx ", prof.scalarLevel());
            buffer.drawPill(89, 2, pillText, ColorPalette.BG_DEFAULT, tierColor(prof.getTier()), renderMode);
            buffer.drawText(89 + pillText.length() + 4, 2, sfxIcon + " " + (soundManager.isEnabled() ? "ON " : "OFF"),
                soundManager.isEnabled() ? ColorPalette.SUCCESS : ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        }

        // Pixelated World Map
        boolean wide = w >= 120 && h >= 32;
        int tileW = wide ? 3 : 2;
        int tileH = wide ? 2 : 1;
        int mapX = 3;
        int mapY = 4;

        for (int y = 0; y < worldMap.getHeight(); y++) {
            for (int x = 0; x < worldMap.getWidth(); x++) {
                boolean isPlayer = (x == worldMap.getPlayerX() && y == worldMap.getPlayerY());
                renderMapTile(buffer, mapX + x * tileW, mapY + y * tileH, tileW, tileH, x, y, worldMap.getTile(x, y), isPlayer);
            }
        }

        // Right-side Hero, Bayesian & Legend Panels
        int mapRight = mapX + worldMap.getWidth() * tileW;
        int panelX = Math.max(mapRight + 3, Math.min(90, w - 48));
        int panelW = Math.max(26, w - panelX - 2);

        if (panelW >= 36 && h >= 30) {
            buffer.drawStyledBox(panelX, 4, panelW, 8, "HERO GEAR & STATS", ColorPalette.HIGHLIGHT, renderMode);
            buffer.drawText(panelX + 2, 5, "Weapon: " + player.getEquippedWeapon().getName() + " (ATK " + player.getEffectiveAttack() + ")",
                ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, 6, "Armor : " + player.getEquippedArmor().getName() + " (DEF " + player.getEffectiveDefense() + ")",
                ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, 7, "Crit  : " + Math.round(player.getEffectiveCritChance() * 100) + "%   Speed: " + player.getSpeed(),
                ColorPalette.BORDER, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, 9, "Potions: " + player.getInventory().getConsumables().size() + " types  |  Gear bag: " + player.getInventory().getGearItems().size(),
                ColorPalette.SUCCESS, ColorPalette.BG_DEFAULT);

            buffer.drawStyledBox(panelX, 13, panelW, 8, "BAYESIAN SKILL & 8-TIER ADAPTATION", ColorPalette.BORDER, renderMode);
            renderAnalyticsPanel(buffer, panelX + 2, 14);

            buffer.drawStyledBox(panelX, 22, panelW, 10, "PIXEL WORLD LEGEND", ColorPalette.GRASS_BRIGHT, renderMode);
            String lHero = ascii ? "@" : "\uF521";
            String lGrass = ascii ? "," : "\uF06C";
            String lShrine = ascii ? "+" : "\uF004";
            String lCamp = ascii ? "E" : "\uF06D";
            String lChest = ascii ? "T" : "\uF219";
            buffer.drawText(panelX + 2, 23, lHero + "  Hero (You)            " + lShrine + "  Healing Shrine", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, 24, lGrass + "  Pixel Grass (Battles) " + lCamp + "  Enemy Camp", ColorPalette.GRASS_BRIGHT, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, 25, lChest + "  Treasure Chest        >  Stage Portal", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, 26, "B  Mythical Boss (Cerberus/Medusa/Hydra/Chimera/Cyclops)", ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, 27, "X  FINAL BOSS: MINOTAUR (Stage 2 Heart)", ColorPalette.ARCANE, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, 29, "Tiers: Noob -> Amateur -> Skilled -> Pro -> Adv -> Extreme -> Demonic -> Apollyon", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        } else {
            renderAnalyticsPanel(buffer, Math.min(48, Math.max(26, w - 30)), 4);
        }

        buffer.drawText(3, h - 3, "[WASD/Arrows] Move  [I] Inventory & Gear  [V] Save  [M] Render  [F] Diff  [N] Sound  [Q] Quit",
            ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        buffer.drawText(3, h - 2, statusBanner, ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void renderMapTile(
        ScreenBuffer buffer,
        int sx,
        int sy,
        int tileW,
        int tileH,
        int mx,
        int my,
        WorldMap.Tile tile,
        boolean isPlayer
    ) {
        int hash = Math.abs((mx * 73856093) ^ (my * 19349663));
        boolean ascii = renderMode == RenderMode.PLAIN_ASCII;
        boolean labyrinth = worldMap.getCurrentStage() == 1;
        TextColor baseGrassBg = labyrinth ? ColorPalette.STONE_DARK : ColorPalette.GRASS_DARK;
        TextColor bladeColor = labyrinth ? ColorPalette.DANGER : ColorPalette.GRASS_BRIGHT;
        TextColor wallBg = labyrinth ? ColorPalette.SKY_NIGHT : ColorPalette.STONE_DARK;

        for (int dy = 0; dy < tileH; dy++) {
            for (int dx = 0; dx < tileW; dx++) {
                int px = sx + dx;
                int py = sy + dy;
                if (isPlayer) {
                    if (dx == 0 && dy == 0) {
                        buffer.setCell(px, py, '@', ColorPalette.HIGHLIGHT, ascii ? ColorPalette.BG_DEFAULT : ColorPalette.SKY_NIGHT);
                    } else {
                        buffer.setCell(px, py, ascii ? ' ' : (dx == 1 ? '\uF521' : '\u2591'),
                            ColorPalette.HIGHLIGHT, ascii ? ColorPalette.BG_DEFAULT : ColorPalette.SKY_NIGHT);
                    }
                    continue;
                }

                switch (tile) {
                    case TALL_GRASS -> {
                        if (ascii) {
                            char ch = ((hash + dx + dy) % 3 == 0) ? '"' : ',';
                            buffer.setCell(px, py, ch, bladeColor, ColorPalette.BG_DEFAULT);
                        } else {
                            // Organic pixelated grass using verified 2x2 quadrants + Nerd Font leaf/flower accents
                            int variant = (hash + dx * 3 + dy * 5) % 16;
                            char ch;
                            TextColor fg;
                            if (variant == 0) {
                                ch = '\uF005'; // tiny star flower
                                fg = ColorPalette.HIGHLIGHT;
                            } else if (variant == 1) {
                                ch = '\uF06C'; // Nerd Font leaf tuft
                                fg = bladeColor;
                            } else {
                                char[] quadrants = {'\u2598', '\u259D', '\u259A', '\u259E', '\u2591', '\u2592', '\u2593'};
                                ch = quadrants[variant % quadrants.length];
                                fg = (variant % 3 == 0) ? ColorPalette.GRASS_DARK : bladeColor;
                            }
                            buffer.setCell(px, py, ch, fg, baseGrassBg);
                        }
                    }
                    case FLOOR -> {
                        if (ascii) {
                            buffer.setCell(px, py, dx == 0 && dy == 0 ? '.' : ' ', ColorPalette.GRASS_DARK, ColorPalette.BG_DEFAULT);
                        } else {
                            boolean speck = ((hash + dx * 7 + dy) % 5 == 0);
                            char ch = speck ? '\u2591' : ' ';
                            TextColor fg = speck ? (labyrinth ? ColorPalette.MUTED : ColorPalette.GRASS_BRIGHT) : baseGrassBg;
                            buffer.setCell(px, py, ch, fg, baseGrassBg);
                        }
                    }
                    case WALL -> {
                        if (ascii) {
                            buffer.setCell(px, py, '#', ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
                        } else {
                            char ch = (dy == 0 && dx == 0) ? '\uE0BE'
                                : ((dy == 0 && dx == tileW - 1) ? '\uE0BC'
                                : (((dx + dy) % 2 == 0) ? '\u2593' : '\u2588'));
                            buffer.setCell(px, py, ch, labyrinth ? ColorPalette.BORDER : ColorPalette.MUTED, wallBg);
                        }
                    }
                    case SHRINE -> {
                        if (ascii) {
                            buffer.setCell(px, py, '+', ColorPalette.MP_BAR, ColorPalette.BG_DEFAULT);
                        } else {
                            char ch = (dx == 0 && dy == 0) ? '\uF004' : '\u2591';
                            buffer.setCell(px, py, ch, ColorPalette.HIGHLIGHT, ColorPalette.BORDER);
                        }
                    }
                    case ENEMY_CAMP -> {
                        if (ascii) {
                            buffer.setCell(px, py, 'E', ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
                        } else {
                            char ch = (dx == 0 && dy == 0) ? '\uF06D' : '\u2592';
                            buffer.setCell(px, py, ch, ColorPalette.HIGHLIGHT, ColorPalette.DANGER);
                        }
                    }
                    case TREASURE -> {
                        if (ascii) {
                            buffer.setCell(px, py, 'T', ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
                        } else {
                            char ch = (dx == 0 && dy == 0) ? '\uF219' : '\u2584';
                            buffer.setCell(px, py, ch, ColorPalette.BG_DEFAULT, ColorPalette.HIGHLIGHT);
                        }
                    }
                    case BOSS -> {
                        if (ascii) {
                            buffer.setCell(px, py, 'B', ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
                        } else {
                            char ch = (dx == 0 && dy == 0) ? '\uF521' : '\u2593';
                            buffer.setCell(px, py, ch, ColorPalette.HIGHLIGHT, ColorPalette.DANGER);
                        }
                    }
                    case FINAL_BOSS -> {
                        if (ascii) {
                            buffer.setCell(px, py, 'X', ColorPalette.ARCANE, ColorPalette.BG_DEFAULT);
                        } else {
                            char ch = (dx == 0 && dy == 0) ? '\uF521' : '\uF06D';
                            buffer.setCell(px, py, ch, ColorPalette.HIGHLIGHT, ColorPalette.ARCANE);
                        }
                    }
                    case PORTAL -> {
                        if (ascii) {
                            buffer.setCell(px, py, '>', ColorPalette.BORDER, ColorPalette.BG_DEFAULT);
                        } else {
                            char ch = (dx == 0 && dy == 0) ? '\uE0B0' : '\u2592';
                            buffer.setCell(px, py, ch, ColorPalette.HIGHLIGHT, ColorPalette.MP_BAR);
                        }
                    }
                }
            }
        }
    }

    private void renderCombat(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        DifficultyProfile profile = difficultyController.getCurrentProfile();
        String tierLabel = profile.getTier().getDisplayName();
        String title = activeEnemy.isBoss()
            ? String.format("BOSS BATTLE: %s (%s) | Turn %d | %s %.2fx | SFX: %s",
                activeEnemy.getName().toUpperCase(), activeEnemy.getTitle(),
                combatEngine.getTurnNumber(), tierLabel, profile.scalarLevel(), soundManager.isEnabled() ? "ON" : "OFF")
            : String.format("COMBAT - Turn %d | Tier: %s (%.2fx %s) | SFX: %s",
                combatEngine.getTurnNumber(), tierLabel, profile.scalarLevel(), difficultyController.getMode(),
                soundManager.isEnabled() ? "ON" : "OFF");
        buffer.drawStyledBox(0, 0, w, h, title, activeEnemy.isBoss() ? ColorPalette.DANGER : ColorPalette.BORDER, renderMode);

        Sprite heroSprite = spriteLoader.getOrLoadBuiltIn("hero");
        Sprite enemySprite = spriteLoader.getOrLoadBuiltIn(activeEnemy.getSpriteId());

        boolean compact = w < 106 || h < 32;
        int grassTop = compact ? 9 : 17;
        int grassBottom = compact ? 11 : 22;
        renderBattleLandscape(buffer, 1, 2, w - 2, grassTop, grassBottom, worldMap.getCurrentStage());

        int heroRows = renderMode == RenderMode.HALF_BLOCKS ? (heroSprite.getHeight() + 1) / 2 : heroSprite.getHeight();
        int heroCols = renderMode == RenderMode.COLORED_BLOCKS ? heroSprite.getWidth() * 2 : heroSprite.getWidth();
        int enemyRows = renderMode == RenderMode.HALF_BLOCKS ? (enemySprite.getHeight() + 1) / 2 : enemySprite.getHeight();
        int enemyCols = renderMode == RenderMode.COLORED_BLOCKS ? enemySprite.getWidth() * 2 : enemySprite.getWidth();

        int baseHeroX = compact ? 4 : 12;
        int baseEnemyX = compact ? Math.max(28, w - enemyCols - 4) : Math.max(70, w - enemyCols - 12);
        int heroX = baseHeroX + combatVisual.heroOffsetX;
        int enemyX = baseEnemyX + combatVisual.enemyOffsetX;
        int heroY = Math.max(2, grassBottom - heroRows + 1);
        int enemyY = Math.max(2, grassBottom - enemyRows + 1);

        int shadowY = Math.min(grassBottom, grassBottom - 1);
        if (renderMode != RenderMode.PLAIN_ASCII) {
            buffer.fillRect(heroX + 2, shadowY, Math.max(8, heroCols - 4), 1, '\u2580', ColorPalette.STONE_DARK, ColorPalette.GRASS_DARK);
            buffer.fillRect(enemyX + 2, shadowY, Math.max(8, enemyCols - 4), 1, '\u2580', ColorPalette.STONE_DARK, ColorPalette.GRASS_DARK);
        }

        buffer.drawSprite(heroX, heroY, heroSprite, renderMode, combatVisual.heroFlash);
        buffer.drawSprite(enemyX, enemyY, enemySprite, renderMode, combatVisual.enemyFlash);

        if (player.isDefending()) {
            String sh = renderMode == RenderMode.PLAIN_ASCII ? "[SHIELD GUARD]" : "\uF132 SHIELD GUARD \uF132";
            buffer.drawPill(heroX + 2, Math.max(1, heroY - 1), sh, ColorPalette.BG_DEFAULT, ColorPalette.BORDER, renderMode);
        }
        if (activeEnemy.isDefending()) {
            String eg = renderMode == RenderMode.PLAIN_ASCII ? "[ENEMY GUARD]" : "\uF132 ENEMY GUARD \uF132";
            buffer.drawPill(enemyX + 2, Math.max(1, enemyY - 1), eg, ColorPalette.BG_DEFAULT, ColorPalette.HIGHLIGHT, renderMode);
        } else if (!compact) {
            buffer.drawText(enemyX, Math.max(1, enemyY - 1), enemyTacticHint(activeEnemy), ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
        }

        if (combatVisual.projectileText != null) {
            int startX = baseHeroX + heroCols;
            int endX = Math.max(startX + 4, baseEnemyX - combatVisual.projectileText.length());
            int fxX = (int) Math.round(startX + (endX - startX) * combatVisual.projectileProgress);
            int fxY = heroY + (heroRows / 2);
            buffer.drawText(fxX, fxY, combatVisual.projectileText, combatVisual.projectileColor, ColorPalette.BG_DEFAULT);
        }

        if (combatVisual.heroPopup != null) {
            buffer.drawText(heroX + 4, Math.max(1, heroY - 2), combatVisual.heroPopup, combatVisual.heroPopupColor, ColorPalette.BG_DEFAULT);
        }
        if (combatVisual.enemyPopup != null) {
            buffer.drawText(enemyX + 4, Math.max(1, enemyY - 2), combatVisual.enemyPopup, combatVisual.enemyPopupColor, ColorPalette.BG_DEFAULT);
        }

        if (combatVisual.timingBarActive) {
            renderTimingBarOverlay(buffer, w, grassBottom + 1);
        } else if (combatVisual.enemySliderActive) {
            renderEnemySliderOverlay(buffer, w, grassBottom + 1);
        } else if (combatVisual.parryWindowActive) {
            renderParryOverlay(buffer, w, grassBottom + 1);
        }

        int statsY = compact ? 11 : grassBottom + 2;
        if (compact) {
            buffer.drawText(4, statsY, player.getName() + " (Lv." + player.getLevel() + ")", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            buffer.drawText(4, statsY + 1, String.format("HP %3d/%3d ", player.getHp(), player.getEffectiveMaxHp()), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            buffer.drawBar(16, statsY + 1, 14, player.getHp(), player.getEffectiveMaxHp(), hpColor(player.getHpRatio()), renderMode);
            buffer.drawText(4, statsY + 2, String.format("MP %3d/%3d ", player.getMp(), player.getMaxMp()), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            buffer.drawBar(16, statsY + 2, 14, player.getMp(), player.getMaxMp(), ColorPalette.MP_BAR, renderMode);

            buffer.drawText(baseEnemyX, statsY, activeEnemy.getName(), ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
            buffer.drawText(baseEnemyX, statsY + 1, String.format("HP %3d/%3d ", activeEnemy.getHp(), activeEnemy.getEffectiveMaxHp()), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            buffer.drawBar(baseEnemyX + 12, statsY + 1, 12, activeEnemy.getHp(), activeEnemy.getEffectiveMaxHp(), hpColor(activeEnemy.getHpRatio()), renderMode);
        } else {
            int cardW = (w - 8) / 2;
            boolean ascii = renderMode == RenderMode.PLAIN_ASCII;
            String hpTag = ascii ? "HP " : "\uF004 HP ";
            String mpTag = ascii ? "MP " : "\uF0E7 MP ";
            buffer.drawStyledBox(3, statsY, cardW, 5, (ascii ? "" : "\uF521 ") + player.getName() + " (Lv." + player.getLevel() + ")", ColorPalette.HP_HIGH, renderMode);
            buffer.drawText(5, statsY + 1, String.format("%s%3d/%3d ", hpTag, player.getHp(), player.getEffectiveMaxHp()), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            buffer.drawBar(19, statsY + 1, cardW - 19, player.getHp(), player.getEffectiveMaxHp(), hpColor(player.getHpRatio()), renderMode);
            buffer.drawText(5, statsY + 2, String.format("%s%3d/%3d ", mpTag, player.getMp(), player.getMaxMp()), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            buffer.drawBar(19, statsY + 2, cardW - 19, player.getMp(), player.getMaxMp(), ColorPalette.MP_BAR, renderMode);
            buffer.drawText(5, statsY + 3, String.format("ATK %d  %sDEF %d  %sCRIT %d%%  %s%d",
                player.getEffectiveAttack(),
                ascii ? "" : "\uF132 ", player.getEffectiveDefense(),
                ascii ? "" : "\uF0E7 ", Math.round(player.getEffectiveCritChance() * 100),
                ascii ? "Gold " : "\uF219 ", player.getGold()),
                ColorPalette.MUTED, ColorPalette.BG_DEFAULT);

            int rightX = 5 + cardW;
            String enemyHeader = (activeEnemy.isBoss() ? (ascii ? "[BOSS] " : "\uF521 BOSS: ") : "")
                + activeEnemy.getName() + " [" + activeEnemy.getArchetypeId().toUpperCase() + "]";
            buffer.drawStyledBox(rightX, statsY, cardW, 5, enemyHeader, ColorPalette.DANGER, renderMode);
            buffer.drawText(rightX + 2, statsY + 1, String.format("%s%3d/%3d ", hpTag, activeEnemy.getHp(), activeEnemy.getEffectiveMaxHp()), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            buffer.drawBar(rightX + 16, statsY + 1, cardW - 19, activeEnemy.getHp(), activeEnemy.getEffectiveMaxHp(), hpColor(activeEnemy.getHpRatio()), renderMode);
            buffer.drawText(rightX + 2, statsY + 2, String.format("ATK %d  %sDEF %d  SPD %d",
                activeEnemy.getEffectiveAttack(), ascii ? "" : "\uF132 ", activeEnemy.getEffectiveDefense(), activeEnemy.getSpeed()),
                ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            buffer.drawPill(rightX + cardW - tierLabel.length() - 6, statsY + 2,
                " " + tierLabel.toUpperCase() + " ", ColorPalette.BG_DEFAULT, tierColor(profile.getTier()), renderMode);
            buffer.drawText(rightX + 2, statsY + 3, "Last Intent: " + (previousEnemyIntent != null ? previousEnemyIntent.getDisplayName() : "Sizing you up..."),
                ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        }

        int menuY = compact ? Math.min(statsY + 4, h - 8) : statsY + 6;
        int logStartY = compact ? Math.max(menuY + 2, h - 7) : menuY;
        int menuX = 4;

        if (!compact) {
            int menuW = 58;
            int logX = menuX + menuW + 2;
            int logW = Math.max(36, w - logX - 3);
            int panelH = Math.max(8, h - menuY - 2);
            buffer.drawStyledBox(3, menuY, menuW, panelH, "ACTIONS", ColorPalette.HIGHLIGHT, renderMode);
            buffer.drawStyledBox(logX, menuY, logW, panelH, "COMBAT LOG", ColorPalette.BORDER, renderMode);
            renderCombatMenuOptions(buffer, 5, menuY + 2);

            int row = menuY + 1;
            for (String entry : combatLog) {
                if (row >= menuY + panelH - 1) {
                    break;
                }
                TextColor logColor = ColorPalette.FG_DEFAULT;
                if (entry.contains("CRITICAL") || entry.contains("LEVEL UP") || entry.contains("MYTHICAL")) {
                    logColor = ColorPalette.HIGHLIGHT;
                } else if (entry.contains("PARRIED")) {
                    logColor = ColorPalette.BORDER;
                } else if (entry.contains("defeated") || entry.contains("fled")) {
                    logColor = ColorPalette.SUCCESS;
                } else if (entry.contains("fallen") || entry.contains("uses")) {
                    logColor = ColorPalette.DANGER;
                }
                String clipped = entry.length() > logW - 5 ? entry.substring(0, logW - 5) : entry;
                buffer.drawText(logX + 2, row++, "> " + clipped, logColor, ColorPalette.BG_DEFAULT);
            }
        } else {
            renderCombatMenuOptions(buffer, menuX, menuY);
            int row = logStartY;
            for (String entry : combatLog) {
                if (row >= h - 1) {
                    break;
                }
                buffer.drawText(4, row++, "> " + entry, ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            }
        }
    }

    private void renderCombatMenuOptions(ScreenBuffer buffer, int x, int y) {
        if (combatSubMenu == CombatSubMenu.ROOT) {
            buffer.drawText(x, y, "[1] Attack (Timed Strike!)    [4] Defend (-50% DMG)", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            buffer.drawText(x, y + 1, "[2] Abilities (Magic/Skill)   [5] Flee Battle", ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            buffer.drawText(x, y + 2, "[3] Use Potion Item", ColorPalette.SUCCESS, ColorPalette.BG_DEFAULT);
            buffer.drawText(x, y + 4, "Tip: Hit [SPACE] at the center of the meter for CRIT!", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            buffer.drawText(x, y + 5, "     Press [SPACE] during enemy lunge to PARRY (-40% DMG)!", ColorPalette.BORDER, ColorPalette.BG_DEFAULT);
        } else if (combatSubMenu == CombatSubMenu.ABILITIES) {
            buffer.drawText(x, y, "Choose Ability ([Esc] Back):", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            List<Ability> abilities = player.getAbilities();
            for (int i = 0; i < abilities.size(); i++) {
                Ability a = abilities.get(i);
                String cd = a.isReady() ? "Ready" : ("CD:" + a.getRemainingCooldown());
                TextColor col = a.isReady() && player.getMp() >= a.getMpCost() ? ColorPalette.FG_DEFAULT : ColorPalette.STONE_DARK;
                buffer.drawText(x, y + 1 + i,
                    String.format("[%d] %-12s (%2d MP, %s)", i + 1, a.getName(), a.getMpCost(), cd),
                    col, ColorPalette.BG_DEFAULT);
            }
        } else {
            buffer.drawText(x, y, "Choose Item ([Esc] Back):", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            List<Inventory.Slot> potions = player.getInventory().getConsumables();
            if (potions.isEmpty()) {
                buffer.drawText(x, y + 1, "(No usable potions)", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            } else {
                for (int i = 0; i < potions.size(); i++) {
                    Inventory.Slot slot = potions.get(i);
                    buffer.drawText(x, y + 1 + i,
                        String.format("[%d] %s x%d", i + 1, slot.item().getName(), slot.quantity()),
                        ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
                }
            }
        }
    }

    private void renderTimingBarOverlay(ScreenBuffer buffer, int w, int y) {
        int barLen = Math.min(58, Math.max(26, w - 24));
        int boxW = barLen + 6;
        int boxX = Math.max(2, (w - boxW) / 2);
        int boxY = Math.max(2, y - 4);
        buffer.fillRect(boxX, boxY, boxW, 5, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(boxX, boxY, boxW, 5, combatVisual.timingLabel, ColorPalette.HIGHLIGHT, renderMode);

        // Stage progress row (e.g. Stage 2/3  [OK] [>>] [..])
        StringBuilder stageText = new StringBuilder();
        stageText.append("Stage ").append(combatVisual.timingStage).append("/").append(combatVisual.timingTotalStages).append("  ");
        int infoX = boxX + 3;
        buffer.drawText(infoX, boxY + 1, stageText.toString(), ColorPalette.BORDER, ColorPalette.BG_DEFAULT);
        int dotX = infoX + stageText.length();
        for (int s = 0; s < combatVisual.timingTotalStages; s++) {
            int res = s < combatVisual.timingStageResults.length ? combatVisual.timingStageResults[s] : 0;
            String badge;
            TextColor col;
            if (res > 0) {
                badge = "[Y]";
                col = ColorPalette.HIGHLIGHT;
            } else if (res < 0) {
                badge = "[X]";
                col = ColorPalette.DANGER;
            } else if (s + 1 == combatVisual.timingStage) {
                badge = "[>]";
                col = ColorPalette.FG_DEFAULT;
            } else {
                badge = "[ ]";
                col = ColorPalette.MUTED;
            }
            buffer.drawText(dotX, boxY + 1, badge + " ", col, ColorPalette.BG_DEFAULT);
            dotX += 4;
        }

        int barX = boxX + 3;
        int barY = boxY + 3;
        int cursorIdx = Math.min(barLen - 1, Math.max(0, (int) Math.round(combatVisual.timingCursor * (barLen - 1))));
        double halfYellow = combatVisual.timingYellowHalfWidth;
        double target = combatVisual.timingTargetCenter;

        for (int i = 0; i < barLen; i++) {
            double norm = (double) i / Math.max(1, barLen - 1);
            double dist = Math.abs(norm - target);
            char ch;
            TextColor fg;
            TextColor bg = ColorPalette.BG_DEFAULT;

            if (i == cursorIdx) {
                ch = renderMode == RenderMode.PLAIN_ASCII ? 'V' : '\u25C6';
                fg = ColorPalette.FG_DEFAULT;
                bg = ColorPalette.DANGER;
            } else if (dist <= halfYellow) {
                ch = dist <= halfYellow * 0.35 ? '*' : ' ';
                fg = ColorPalette.BG_DEFAULT;
                bg = ColorPalette.HIGHLIGHT;
                if (renderMode == RenderMode.PLAIN_ASCII) {
                    ch = 'Y';
                    fg = ColorPalette.HIGHLIGHT;
                    bg = ColorPalette.BG_DEFAULT;
                }
            } else if (dist <= halfYellow * 2.1) {
                ch = renderMode == RenderMode.PLAIN_ASCII ? '=' : '\u2593';
                fg = ColorPalette.SUCCESS;
            } else if (dist <= halfYellow * 3.4) {
                ch = renderMode == RenderMode.PLAIN_ASCII ? '-' : '\u2592';
                fg = ColorPalette.BORDER;
            } else {
                ch = renderMode == RenderMode.PLAIN_ASCII ? '.' : '\u2591';
                fg = ColorPalette.MUTED;
            }
            buffer.setCell(barX + i, barY, ch, fg, bg);
        }
    }

    private void renderEnemySliderOverlay(ScreenBuffer buffer, int w, int y) {
        int barLen = Math.min(54, Math.max(24, w - 24));
        int boxW = barLen + 6;
        int boxX = Math.max(2, (w - boxW) / 2);
        int boxY = Math.max(2, y - 4);
        buffer.fillRect(boxX, boxY, boxW, 5, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(boxX, boxY, boxW, 5, combatVisual.enemySliderTitle, ColorPalette.ARCANE, renderMode);

        String status = combatVisual.enemySliderStatus.isEmpty()
            ? "Enemy timing its strike..."
            : combatVisual.enemySliderStatus;
        buffer.drawText(boxX + 3, boxY + 1, status, ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);

        int barX = boxX + 3;
        int barY = boxY + 3;
        int cursorIdx = Math.min(barLen - 1, Math.max(0, (int) Math.round(combatVisual.enemySliderCursor * (barLen - 1))));
        double halfYellow = combatVisual.enemySliderYellowHalfWidth;
        double target = combatVisual.enemySliderTargetCenter;

        for (int i = 0; i < barLen; i++) {
            double norm = (double) i / Math.max(1, barLen - 1);
            double dist = Math.abs(norm - target);
            char ch;
            TextColor fg;
            TextColor bg = ColorPalette.BG_DEFAULT;

            if (i == cursorIdx) {
                ch = renderMode == RenderMode.PLAIN_ASCII ? 'E' : '\u25C6';
                fg = ColorPalette.FG_DEFAULT;
                bg = ColorPalette.ARCANE;
            } else if (dist <= halfYellow) {
                ch = dist <= halfYellow * 0.35 ? '*' : ' ';
                fg = ColorPalette.BG_DEFAULT;
                bg = ColorPalette.HIGHLIGHT;
                if (renderMode == RenderMode.PLAIN_ASCII) {
                    ch = 'Y';
                    fg = ColorPalette.HIGHLIGHT;
                    bg = ColorPalette.BG_DEFAULT;
                }
            } else if (dist <= halfYellow * 2.2) {
                ch = renderMode == RenderMode.PLAIN_ASCII ? '=' : '\u2593';
                fg = ColorPalette.DANGER;
            } else {
                ch = renderMode == RenderMode.PLAIN_ASCII ? '.' : '\u2591';
                fg = ColorPalette.STONE_DARK;
            }
            buffer.setCell(barX + i, barY, ch, fg, bg);
        }
    }

    private void renderParryOverlay(ScreenBuffer buffer, int w, int y) {
        int barLen = Math.min(52, Math.max(24, w - 24));
        int boxW = barLen + 6;
        int boxX = Math.max(2, (w - boxW) / 2);
        int boxY = Math.max(2, y - 4);
        buffer.fillRect(boxX, boxY, boxW, 4, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(boxX, boxY, boxW, 4, combatVisual.parryPrompt, ColorPalette.DANGER, renderMode);

        int barX = boxX + 3;
        int barY = boxY + 2;
        int cursorIdx = Math.min(barLen - 1, Math.max(0, (int) Math.round(combatVisual.parryProgress * (barLen - 1))));
        double halfYellow = combatVisual.parryYellowHalfWidth;
        double target = combatVisual.parryTargetCenter;

        for (int i = 0; i < barLen; i++) {
            double norm = (double) i / Math.max(1, barLen - 1);
            double dist = Math.abs(norm - target);
            char ch;
            TextColor fg;
            TextColor bg = ColorPalette.BG_DEFAULT;

            if (i == cursorIdx) {
                ch = renderMode == RenderMode.PLAIN_ASCII ? 'V' : '\u25C6';
                fg = ColorPalette.FG_DEFAULT;
                bg = ColorPalette.DANGER;
            } else if (dist <= halfYellow) {
                ch = renderMode == RenderMode.PLAIN_ASCII ? 'P' : '\uF132';
                fg = ColorPalette.BG_DEFAULT;
                bg = ColorPalette.HIGHLIGHT;
                if (renderMode == RenderMode.PLAIN_ASCII) {
                    fg = ColorPalette.HIGHLIGHT;
                    bg = ColorPalette.BG_DEFAULT;
                }
            } else {
                ch = renderMode == RenderMode.PLAIN_ASCII ? '-' : '\u2591';
                fg = ColorPalette.STONE_DARK;
            }
            buffer.setCell(barX + i, barY, ch, fg, bg);
        }
    }

    /**
     * Renders a pixelated sky, jagged wedge mountain peaks, and lush pixelated grass meadow.
     */
    private void renderBattleLandscape(ScreenBuffer buffer, int x, int skyTop, int width, int grassTop, int grassBottom, int stage) {
        boolean ascii = renderMode == RenderMode.PLAIN_ASCII;
        boolean labyrinth = stage == 1;
        TextColor ridgeColor = labyrinth ? ColorPalette.STONE_DARK : ColorPalette.GRASS_DARK;
        TextColor grassBase = labyrinth ? ColorPalette.STONE_DARK : ColorPalette.GRASS_DARK;
        TextColor grassTip = labyrinth ? ColorPalette.DANGER : ColorPalette.GRASS_BRIGHT;

        for (int py = skyTop; py < grassTop; py++) {
            for (int px = x; px < x + width; px++) {
                int hash = Math.abs((px * 73856093) ^ (py * 83492791));
                if (py == grassTop - 1) {
                    int mod = px % 8;
                    if (!ascii) {
                        // Powerline diagonal wedges form crisp symmetrical mountain slopes
                        char ch = (mod == 0) ? '\uE0BA' : (mod == 7 ? '\uE0B8' : '\u2588');
                        buffer.setCell(px, py, ch, ridgeColor, ColorPalette.BG_DEFAULT);
                    } else if (mod != 4) {
                        buffer.setCell(px, py, '^', ridgeColor, ColorPalette.BG_DEFAULT);
                    }
                } else if (py == grassTop - 2 && (px % 8 >= 1 && px % 8 <= 6)) {
                    if (!ascii) {
                        int mod = px % 8;
                        char peak = (mod == 1) ? '\uE0BA' : (mod == 6 ? '\uE0B8' : '\u2584');
                        buffer.setCell(px, py, peak, labyrinth ? ColorPalette.DANGER : ColorPalette.GRASS_DARK, ColorPalette.BG_DEFAULT);
                    }
                } else if (hash % 31 == 0) {
                    char star = ascii ? '.' : (hash % 2 == 0 ? '\uF005' : '\u2598');
                    TextColor starCol = labyrinth ? ColorPalette.DANGER : ((hash % 2 == 0) ? ColorPalette.BORDER : ColorPalette.HIGHLIGHT);
                    buffer.setCell(px, py, star, starCol, ColorPalette.BG_DEFAULT);
                }
            }
        }

        for (int py = grassTop; py <= grassBottom; py++) {
            for (int px = x; px < x + width; px++) {
                int hash = Math.abs((px * 73856093) ^ (py * 19349663));
                if (ascii) {
                    char ch = (py == grassTop) ? '"' : ((hash % 4 == 0) ? 'v' : ',');
                    buffer.setCell(px, py, ch, (hash % 3 == 0) ? grassTip : ColorPalette.GRASS_DARK, ColorPalette.BG_DEFAULT);
                } else if (py == grassTop) {
                    // Organic ragged top edge of grass horizon using verified sub-pixel quadrants
                    char[] topEdge = {'\u2584', '\u2596', '\u2597', '\u259A', '\u259E'};
                    buffer.setCell(px, py, topEdge[hash % topEdge.length], grassTip, ColorPalette.BG_DEFAULT);
                } else {
                    int mod = hash % 28;
                    char ch;
                    TextColor fg;
                    if (mod == 0) {
                        ch = '\uF005'; // tiny blossom
                        fg = ColorPalette.HIGHLIGHT;
                    } else if (mod == 1 || mod == 2) {
                        ch = '\uF06C'; // Nerd Font leaf tuft
                        fg = grassTip;
                    } else {
                        char[] grassPixels = {'\u2598', '\u259D', '\u2596', '\u2597', '\u2592', '\u2593', '\u2591'};
                        ch = grassPixels[hash % grassPixels.length];
                        fg = (hash % 3 == 0) ? grassTip : ColorPalette.GRASS_DARK;
                    }
                    buffer.setCell(px, py, ch, fg, grassBase);
                }
            }
        }
    }

    private static String enemyTacticHint(Enemy enemy) {
        return switch (enemy.getArchetypeId()) {
            case "goblin" -> "[Trait: Interrupts Ability Spam]";
            case "orc" -> "[Trait: Crushes Turtle Guard]";
            case "skeleton" -> "[Trait: Shields Heavy Attacks]";
            case "cerberus" -> "[Boss: Multi-Fang Gatekeeper]";
            case "medusa" -> "[Boss: Petrifying MP Drain]";
            case "hydra" -> "[Boss: Regenerating Nine-Headed Beast]";
            case "chimera" -> "[Boss: Tartarus Flame Predator]";
            case "cyclops" -> "[Boss: Forge Guard-Crusher]";
            case "minotaur" -> "[FINAL BOSS: Lord of the Labyrinth]";
            default -> "[Tactical Foe]";
        };
    }

    private void renderInventory(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.drawStyledBox(0, 0, w, h, "INVENTORY & EQUIPMENT", ColorPalette.BORDER, renderMode);
        buffer.drawText(4, 2, "Equipped Weapon: " + player.getEquippedWeapon().getName()
            + " (ATK " + player.getEffectiveAttack() + ", +" + Math.round(player.getEquippedWeapon().getCritBonus() * 100) + "% Crit)",
            ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        buffer.drawText(4, 3, "Equipped Armor : " + player.getEquippedArmor().getName()
            + " (DEF " + player.getEffectiveDefense() + ", +" + player.getEquippedArmor().getMaxHpBonus() + " Max HP)",
            ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);

        buffer.drawText(4, 5, "Potions & Gear (press [1-9] to use potion or equip gear, [Esc/I] to return):",
            ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);

        List<Inventory.Slot> ordered = new ArrayList<>();
        ordered.addAll(player.getInventory().getConsumables());
        ordered.addAll(player.getInventory().getGearItems());

        for (int i = 0; i < ordered.size() && i < 9; i++) {
            Inventory.Slot s = ordered.get(i);
            String tag = (s.item() instanceof Potion) ? "[USE]  " : "[EQUIP]";
            TextColor col = (s.item() instanceof Potion) ? ColorPalette.SUCCESS : ColorPalette.BORDER;
            buffer.drawText(4, 7 + i, String.format("[%d] %s %s x%d - %s",
                i + 1, tag, s.item().getName(), s.quantity(), s.item().getDescription()),
                col, ColorPalette.BG_DEFAULT);
        }
        if (ordered.isEmpty()) {
            buffer.drawText(4, 7, "(Inventory is empty)", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        }
        buffer.drawText(4, h - 2, statusBanner, ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void renderSummaryScreen(ScreenBuffer buffer, String heading, TextColor color) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        boolean ascii = renderMode == RenderMode.PLAIN_ASCII;
        buffer.drawStyledBox(0, 0, w, h, (ascii ? "" : "\uF091 ") + heading, color, renderMode);
        buffer.drawPill(4, 3, " " + heading + " ", ColorPalette.BG_DEFAULT, color, renderMode);
        buffer.drawText(4, 5, statusBanner, ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawText(4, 7, String.format("Hero Level: %d  |  Gold: %d  |  Encounters: %d  |  Victories: %d",
            player.getLevel(), player.getGold(), telemetry.getCompletedEncounterCount(), telemetry.getVictoryCount()),
            ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        renderAnalyticsPanel(buffer, 4, 9);
        buffer.drawText(4, h - 2, "Press [Enter] or [1] to continue.", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void renderAnalyticsPanel(ScreenBuffer buffer, int x, int y) {
        PlayerSkillModel model = bayesianEstimator.getCurrentModel();
        DifficultyProfile profile = difficultyController.getCurrentProfile();
        DifficultyTier tier = profile.getTier();
        buffer.drawText(x, y, "BAYESIAN SKILL MODEL", ColorPalette.BORDER, ColorPalette.BG_DEFAULT);
        buffer.drawText(x, y + 1, String.format("Beg: %4.1f%% Int: %4.1f%% Adv: %4.1f%%",
            model.probabilityOf(SkillLevel.BEGINNER) * 100.0,
            model.probabilityOf(SkillLevel.INTERMEDIATE) * 100.0,
            model.probabilityOf(SkillLevel.ADVANCED) * 100.0),
            ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawText(x, y + 2, String.format("Est: %-12s Conf: %4.0f%%",
            model.getMostLikelySkill(), model.getConfidence() * 100.0),
            ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        buffer.drawText(x, y + 3, String.format("Tier: %-9s (%.2fx %s)",
            tier.getDisplayName(), profile.scalarLevel(), difficultyController.getMode()),
            tierColor(tier), ColorPalette.BG_DEFAULT);
        buffer.drawText(x, y + 4, String.format("Enemy Scale: ATK %.2fx | DEF %.2fx | HP %.2fx",
            profile.damageMultiplier(), profile.defenseMultiplier(), profile.getHpMultiplier()),
            ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
    }

    private static TextColor tierColor(DifficultyTier tier) {
        return switch (tier) {
            case NOOB, AMATEUR -> ColorPalette.SUCCESS;
            case SKILLED, PRO -> ColorPalette.BORDER;
            case ADVANCED, EXTREME -> ColorPalette.HIGHLIGHT;
            case DEMONIC -> ColorPalette.DANGER;
            case APOLLYON -> ColorPalette.ARCANE;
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
