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
import com.adaptiverpg.combat.CombatDialogue;
import com.adaptiverpg.combat.CombatEngine;
import com.adaptiverpg.combat.CombatResult;
import com.adaptiverpg.combat.ElementalAffinity;
import com.adaptiverpg.entities.Enemy;
import com.adaptiverpg.entities.Player;
import com.adaptiverpg.entities.Pet;
import com.adaptiverpg.renderer.PetArt;
import com.adaptiverpg.renderer.HeroLook;
import com.adaptiverpg.renderer.WeaponFx;
import com.adaptiverpg.renderer.BossArt;
import com.adaptiverpg.renderer.Element;
import com.adaptiverpg.entities.enemies.EnemyFactory;
import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.inventory.Armor;
import com.adaptiverpg.inventory.Inventory;
import com.adaptiverpg.inventory.Item;
import com.adaptiverpg.inventory.Potion;
import com.adaptiverpg.inventory.Weapon;
import com.adaptiverpg.renderer.ColorPalette;
import com.adaptiverpg.renderer.CombatFx;
import com.adaptiverpg.renderer.DungeonArt;
import com.adaptiverpg.renderer.PixelArt;
import com.adaptiverpg.renderer.PixelCanvas;
import com.adaptiverpg.renderer.RenderMode;
import com.adaptiverpg.renderer.ScreenBuffer;
import com.adaptiverpg.renderer.Sprite;
import com.adaptiverpg.renderer.SpriteLoader;
import com.googlecode.lanterna.TextColor;
import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.input.KeyType;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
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

        private CombatFx.Kind fx = CombatFx.Kind.NONE;
        private double fxProgress;
        private boolean fxOnEnemy;
        private boolean fxCrit;
        private int shake;
        private double enemyDissolve;
        private double heroDissolve;
        private String heroSpeech;
        private String enemySpeech;
        private boolean battleIntroActive;
        private double battleIntroProgress;
        private boolean battleIntroBoss;
        private String battleIntroTitle = "";

        public void setFx(CombatFx.Kind kind, double progress, boolean onEnemy, boolean crit) {
            this.fx = kind;
            this.fxProgress = progress;
            this.fxOnEnemy = onEnemy;
            this.fxCrit = crit;
        }
        private Element element = Element.NEUTRAL;
        public void setElement(Element next) { this.element = next; }
        public void setShake(int offset) { this.shake = offset; }
        public void setEnemyDissolve(double amount) { this.enemyDissolve = amount; }
        public void setHeroDissolve(double amount) { this.heroDissolve = amount; }

        public void reset() {
            this.fx = CombatFx.Kind.NONE;
            this.fxProgress = 0.0;
            this.shake = 0;
            this.enemyDissolve = 0.0;
            this.heroDissolve = 0.0;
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
            this.battleIntroActive = false;
            this.battleIntroProgress = 0.0;
        }

        public void setSpeechBubbles(String heroLine, String enemyLine) {
            this.heroSpeech = heroLine;
            this.enemySpeech = enemyLine;
        }
        public String getHeroSpeech() { return heroSpeech; }
        public String getEnemySpeech() { return enemySpeech; }

        public void setBattleIntro(boolean active, double progress, boolean boss, String title) {
            this.battleIntroActive = active;
            this.battleIntroProgress = Math.max(0.0, Math.min(1.0, progress));
            this.battleIntroBoss = boss;
            this.battleIntroTitle = title != null ? title : "";
        }
        public boolean isBattleIntroActive() { return battleIntroActive; }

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
    private final AdaptiveWorldDirector worldDirector;
    private final Codex codex;
    private final Leaderboard leaderboard;
    private final Random random;
    private final CombatVisualState combatVisual = new CombatVisualState();

    private GameState state = GameState.MAIN_MENU;
    private RenderMode renderMode;
    private Player player;
    private WorldMap worldMap;
    private AdaptiveWorldDirector.DirectorPlan directorPlan = AdaptiveWorldDirector.DirectorPlan.balanced();
    private int recentDefeats = 0;
    private Enemy activeEnemy;
    private EncounterTelemetry activeEncounterTelemetry;
    private EnemyIntent previousEnemyIntent;
    private CombatSubMenu combatSubMenu = CombatSubMenu.ROOT;
    private final Deque<String> combatLog = new ArrayDeque<>();
    private String statusBanner = "Selamat datang! Tekan [1] untuk memulai petualangan.";
    private boolean running = true;
    private boolean dirty = true;
    private boolean labyrinthConquered = false;
    private boolean telemetryDashboardOpen = false;
    private boolean telemetryDetailOpen = false;
    private boolean codexOpen = false;
    private int codexTab = 0;
    private int codexPage = 0;
    private boolean leaderboardOpen = false;
    private boolean nameEntryOpen = false;
    private final StringBuilder nameDraft = new StringBuilder();
    private boolean pendingBattleIntro = false;
    private long runStartedAt = System.currentTimeMillis();
    private int runKills = 0;
    private int runBossesDefeated = 0;
    private boolean adminMenuOpen = false;
    private boolean unlockAllStageDoors = false;
    private boolean autoPerfectCheat = false;
    private int adminTargetStage = 0;
    private String adminMessage = "Pilih cheat [1]-[5] atau Kiri/Kanan untuk memilih stage.";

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
        this.worldDirector = new AdaptiveWorldDirector();
        this.codex = new Codex();
        this.leaderboard = new Leaderboard(Leaderboard.defaultPathForSave(config.getSaveFilePath()));
        try {
            this.leaderboard.load();
        } catch (IOException ignored) {
            // Start with an empty leaderboard if file cannot be read
        }
        this.player = new Player("Hero");
        this.worldMap = new WorldMap();
        refreshWorldDirector();
    }

    public Codex getCodex() { return codex; }
    public Leaderboard getLeaderboard() { return leaderboard; }
    public boolean isCodexOpen() { return codexOpen; }
    public boolean isLeaderboardOpen() { return leaderboardOpen; }
    public boolean isNameEntryOpen() { return nameEntryOpen; }
    public String getNameDraft() { return nameDraft.toString(); }
    public boolean consumePendingBattleIntro() {
        boolean pending = pendingBattleIntro;
        pendingBattleIntro = false;
        return pending;
    }
    public boolean isAdminMenuOpen() { return adminMenuOpen; }
    public boolean isGodModeEnabled() { return player.isGodMode(); }
    public boolean isUnlockAllStageDoorsEnabled() { return unlockAllStageDoors; }
    public boolean isAutoPerfectCheatEnabled() { return autoPerfectCheat; }

    private void announceAchievements(List<Achievement> unlocked) {
        if (unlocked == null || unlocked.isEmpty()) {
            return;
        }
        soundManager.playLevelUp();
        for (Achievement ach : unlocked) {
            String msg = "PENCAPAIAN TERBUKA: [" + ach.getTitle() + "] - " + ach.getDescription();
            pushLog(msg);
            statusBanner = msg;
        }
    }

    public AdaptiveWorldDirector.DirectorPlan getDirectorPlan() {
        return directorPlan;
    }

    private void refreshWorldDirector() {
        this.directorPlan = worldDirector.evaluate(
            difficultyController.getCurrentProfile(),
            bayesianEstimator.getCurrentModel(),
            player.getHpRatio(),
            recentDefeats
        );
        worldMap.setDirectorPlan(this.directorPlan);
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

    private long victoryStartedAt;

    private void renderVictory(ScreenBuffer buffer) {
        if (renderMode == RenderMode.PLAIN_ASCII) {
            buffer.drawText(Math.max(0, buffer.getWidth() / 2 - 6), buffer.getHeight() / 2, "*** VICTORY ***",
                ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            return;
        }
        com.adaptiverpg.renderer.PixelCanvas canvas =
            new com.adaptiverpg.renderer.PixelCanvas(buffer.getWidth(), buffer.getHeight());
        com.adaptiverpg.renderer.VictoryFx.draw(canvas, System.currentTimeMillis() - victoryStartedAt);
        canvas.flush(buffer, 0, 0);
    }

    public boolean isTelemetryDashboardOpen() { return telemetryDashboardOpen; }

    private void renderGameOver(ScreenBuffer buffer) {
        if (renderMode == RenderMode.PLAIN_ASCII) {
            renderSummaryScreen(buffer, "GAME OVER", ColorPalette.DANGER);
            return;
        }
        com.adaptiverpg.renderer.PixelCanvas canvas =
            new com.adaptiverpg.renderer.PixelCanvas(buffer.getWidth(), buffer.getHeight());
        com.adaptiverpg.renderer.DefeatFx.draw(canvas, gearedHero(), System.currentTimeMillis() - victoryStartedAt);
        canvas.flush(buffer, 0, 0);
        int cx = buffer.getWidth() / 2;
        button(buffer, cx - 44, buffer.getHeight() - 5, 28, 3, "DASBOR ANALITIK [T]",
            ColorPalette.BORDER, InputAction.OPEN_TELEMETRY);
        button(buffer, cx - 14, buffer.getHeight() - 5, 28, 3, "PAPAN REKOR [R]",
            ColorPalette.ARCANE, InputAction.OPEN_LEADERBOARD);
        button(buffer, cx + 16, buffer.getHeight() - 5, 28, 3, "LANJUT [Enter]",
            ColorPalette.HIGHLIGHT, InputAction.CONFIRM);
    }

    public void transitionTo(GameState next) {
        if (next == state) {
            return;
        }
        if (!state.canTransitionTo(next)) {
            throw new IllegalStateException("Invalid state transition: " + state + " -> " + next);
        }
        this.state = next;
        this.dirty = true;
        if (next == GameState.VICTORY || next == GameState.GAME_OVER) {
            victoryStartedAt = System.currentTimeMillis();
        }
    }

    public void handleInput(InputAction action) {
        if (action == null || action == InputAction.NONE) {
            return;
        }
        if (action == InputAction.QUIT) {
            this.running = false;
            return;
        }
        if (nameEntryOpen) {
            if (action == InputAction.CONFIRM) {
                confirmNameAndStartNewGame();
            } else if (action == InputAction.CANCEL) {
                nameEntryOpen = false;
                soundManager.playMenuSelect();
                dirty = true;
            }
            return;
        }
        if (action == InputAction.OPEN_ADMIN) {
            this.telemetryDashboardOpen = false;
            this.codexOpen = false;
            this.leaderboardOpen = false;
            this.adminMenuOpen = !this.adminMenuOpen;
            if (this.adminMenuOpen) {
                this.adminTargetStage = worldMap.getCurrentStage();
                this.adminMessage = "Menu Admin tersembunyi terbuka. Pilih cheat [1]-[5].";
            }
            soundManager.playMenuSelect();
            this.dirty = true;
            return;
        }
        if (adminMenuOpen) {
            handleAdminInput(action);
            return;
        }
        if (action == InputAction.OPEN_TELEMETRY) {
            this.codexOpen = false;
            this.leaderboardOpen = false;
            this.telemetryDashboardOpen = !this.telemetryDashboardOpen;
            this.telemetryDetailOpen = false;
            soundManager.playMenuSelect();
            this.dirty = true;
            return;
        }
        if (action == InputAction.OPEN_CODEX) {
            this.telemetryDashboardOpen = false;
            this.leaderboardOpen = false;
            this.codexOpen = !this.codexOpen;
            this.codexPage = 0;
            soundManager.playMenuSelect();
            this.dirty = true;
            return;
        }
        if (action == InputAction.OPEN_LEADERBOARD) {
            this.telemetryDashboardOpen = false;
            this.codexOpen = false;
            this.leaderboardOpen = !this.leaderboardOpen;
            soundManager.playMenuSelect();
            this.dirty = true;
            return;
        }
        if (leaderboardOpen) {
            if (action == InputAction.CANCEL || action == InputAction.CONFIRM) {
                this.leaderboardOpen = false;
                soundManager.playMenuSelect();
                this.dirty = true;
            }
            return;
        }
        if (codexOpen) {
            handleCodexInput(action);
            return;
        }
        if (telemetryDashboardOpen) {
            if (action == InputAction.RIGHT) { // tombol [D]
                this.telemetryDetailOpen = !this.telemetryDetailOpen;
                soundManager.playMenuSelect();
                this.dirty = true;
            } else if (action == InputAction.CANCEL || action == InputAction.CONFIRM) {
                this.telemetryDashboardOpen = false;
                soundManager.playMenuSelect();
                this.dirty = true;
            }
            return;
        }
        if (action == InputAction.TOGGLE_RENDER_MODE) {
            this.renderMode = renderMode.next();
            this.statusBanner = "Tampilan: " + renderMode.getDisplayName();
            soundManager.playMenuSelect();
            this.dirty = true;
            return;
        }
        if (action == InputAction.TOGGLE_DIFFICULTY_MODE) {
            GameConfig.DifficultyMode nextMode = difficultyController.cycleMode();
            this.statusBanner = "Kesulitan: " + nextMode + " (" + difficultyController.getCurrentProfile().getTier().getDisplayName() + ")";
            soundManager.playMenuSelect();
            this.dirty = true;
            return;
        }
        if (action == InputAction.TOGGLE_SOUND) {
            boolean on = soundManager.toggle();
            this.statusBanner = "Suara: " + (on ? "NYALA" : "MATI");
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

    public void recordInteractiveParryOutcome(boolean succeeded) {
        if (activeEncounterTelemetry != null) {
            activeEncounterTelemetry.recordParryOutcome(succeeded);
        }
        if (succeeded) {
            announceAchievements(codex.recordParrySuccess());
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

    /** Monster tile {x, y} waiting for the fight/run choice, or being fought. */
    private int[] pendingMonster;
    private int[] engagedMonster;
    private final Set<String> escaped = new HashSet<>();

    private boolean shopOpen;

    private boolean weaponShop;
    private int shopPage;

    private void buyOrEquip(Weapon weapon) {
        if (weapon.getId().equals(player.getEquippedWeapon().getId())) {
            statusBanner = weapon.getName() + " sedang dipakai.";
            return;
        }
        boolean owned = player.getInventory().getQuantity(weapon.getId()) > 0;
        int price = weapon.getAttackBonus() * 8;
        if (!owned && !player.spendGold(price)) {
            statusBanner = "Koin kurang. Harga " + weapon.getName() + " " + price + " gold.";
            return;
        }
        player.getInventory().addItem(player.getEquippedWeapon(), 1);
        if (owned) {
            player.getInventory().removeItem(weapon.getId(), 1);
        }
        player.equipWeapon(weapon);
        soundManager.playLevelUp();
        statusBanner = (owned ? "Memakai " : "Membeli ") + weapon.getName() + "!";
        announceAchievements(codex.recordWeapon(weapon));
    }

    private void renderWeaponShop(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        buffer.fillRect(0, 0, w, buffer.getHeight(), ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        List<Weapon> stock = Weapon.chestPool();
        int pages = (stock.size() + 5) / 6;
        buffer.drawText(3, 1, "TOKO SENJATA   Gold: " + player.getGold() + "   Halaman " + (shopPage + 1) + "/" + pages,
            ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        button(buffer, 100, 0, 22, 3, "< TOKO PET", ColorPalette.BORDER, InputAction.LEFT);
        button(buffer, 124, 0, 22, 3, "KEMBALI [Esc]", ColorPalette.DANGER, InputAction.CANCEL);
        for (int i = 0; i < 6 && shopPage * 6 + i < stock.size(); i++) {
            Weapon wpn = stock.get(shopPage * 6 + i);
            int x = 2 + (i % 3) * 49;
            int y = 3 + (i / 3) * 18;
            boolean active = wpn.getId().equals(player.getEquippedWeapon().getId());
            boolean owned = player.getInventory().getQuantity(wpn.getId()) > 0;
            Element element = Element.of(null, wpn.getId());
            buffer.drawStyledBox(x, y, 47, 17, wpn.getName(),
                active ? ColorPalette.SUCCESS : ColorPalette.BORDER, renderMode);
            PixelCanvas c = new PixelCanvas(45, 13);
            c.clear(0x1C1630);
            c.glow(32, 13, 16, element.mid, 0.35);
            Sprite look = PixelArt.upscale(HeroLook.build(spriteLoader.getOrLoadBuiltIn("hero"), wpn.getId(),
                player.getEquippedArmor().getId()));
            PixelArt.sprite(c, look, 0, -1, 1, -1, 0.0);
            c.flush(buffer, x + 1, y + 1);
            buffer.drawText(x + 2, y + 14, "ATK +" + wpn.getAttackBonus() + "   Crit "
                + Math.round(wpn.getCritBonus() * 100) + "%", ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            button(buffer, x + 2, y + 15, 43, 1,
                "[" + (i + 1) + "] " + (active ? "DIPAKAI" : owned ? "PAKAI" : "BELI " + wpn.getAttackBonus() * 8 + " gold"),
                active ? ColorPalette.SUCCESS : owned ? ColorPalette.BORDER : ColorPalette.HIGHLIGHT, NUMBERS[i]);
        }
        button(buffer, 2, 39, 30, 3, "HALAMAN BERIKUTNYA", ColorPalette.BORDER, InputAction.DOWN);
        buffer.drawText(36, 40, clip(statusBanner, w - 40), ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void handleShopInput(InputAction action) {
        dirty = true;
        if (action == InputAction.CANCEL || action == InputAction.OPEN_SHOP) {
            shopOpen = false;
            return;
        }
        if (action == InputAction.LEFT || action == InputAction.RIGHT) {
            weaponShop = !weaponShop;
            return;
        }
        int idx = optionIndex(action);
        if (weaponShop) {
            List<Weapon> stock = Weapon.chestPool();
            int pages = (stock.size() + 5) / 6;
            if (action == InputAction.UP || action == InputAction.DOWN) {
                shopPage = (shopPage + (action == InputAction.DOWN ? 1 : pages - 1)) % pages;
            } else if (idx >= 0 && idx < 6 && shopPage * 6 + idx < stock.size()) {
                buyOrEquip(stock.get(shopPage * 6 + idx));
            }
            return;
        }
        if (idx == 0) {
            if (!player.spendGold(Pet.EGG_PRICE)) {
                statusBanner = "Koin kurang. Harga telur " + Pet.EGG_PRICE + " gold.";
                return;
            }
            Pet pet = Pet.hatch(random);
            if (player.addPet(pet)) {
                player.setActivePet(pet);
                soundManager.playLevelUp();
                statusBanner = "Telur menetas: " + pet.getTitle() + " [" + pet.getRarity() + "]!";
            } else {
                player.grantRewards(0, Pet.EGG_PRICE / 2);
                statusBanner = "Dapat " + pet.getTitle() + " lagi, koin kembali " + Pet.EGG_PRICE / 2 + ".";
            }
            announceAchievements(codex.recordPetHatched(pet));
        } else if (idx >= 1 && idx <= Pet.values().length) {
            Pet pet = Pet.values()[idx - 1];
            if (player.getPets().contains(pet)) {
                player.setActivePet(pet);
                statusBanner = pet.getTitle() + " sekarang menemanimu.";
            }
        }
    }

    /** Toko bergaya kartu koleksi: setiap pet tampil dengan gambarnya. */
    private void renderShopCards(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        buffer.fillRect(0, 0, w, buffer.getHeight(), ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(0, 0, w, buffer.getHeight(), "TOKO PET", ColorPalette.HIGHLIGHT, renderMode);
        buffer.drawText(3, 2, "Koleksi " + player.getPets().size() + "/" + Pet.values().length
            + "     Gold: " + player.getGold(), ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        InputAction[] picks = {InputAction.OPTION_2, InputAction.OPTION_3, InputAction.OPTION_4,
            InputAction.OPTION_5, InputAction.OPTION_6, InputAction.OPTION_7};
        int cw = 46;
        int left = (w - (3 * cw + 4)) / 2;
        for (Pet pet : Pet.values()) {
            int i = pet.ordinal();
            int x = left + (i % 3) * (cw + 2);
            int y = 3 + (i / 3) * 17;
            boolean owned = player.getPets().contains(pet);
            boolean active = player.getActivePet() == pet;
            TextColor rarity = switch (pet.getRarity()) {
                case "LEGENDARIS" -> ColorPalette.HIGHLIGHT;
                case "EPIK" -> ColorPalette.ARCANE;
                default -> ColorPalette.BORDER;
            };
            buffer.drawStyledBox(x, y, cw, 16, pet.getTitle(), active ? ColorPalette.SUCCESS : rarity, renderMode);
            petImage(buffer, pet, x + (cw - 22) / 2, y + 1, owned ? 0 : 0.35);
            buffer.drawText(x + 3, y + 10, pet.getRarity() + "  (peluang " + pet.getChance() + "%)",
                rarity, ColorPalette.BG_DEFAULT);
            buffer.drawText(x + 3, y + 11, "Serang " + pet.getDamage() + "   Pulih HP " + pet.getHeal()
                + "   Mana " + pet.getMana(), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            button(buffer, x + 3, y + 12, cw - 6, 3,
                (active ? "SEDANG DIPAKAI" : owned ? "PAKAI" : "BELUM PUNYA") + " [" + (i + 2) + "]",
                active ? ColorPalette.SUCCESS : owned ? ColorPalette.HIGHLIGHT : ColorPalette.STONE_DARK, picks[i]);
        }
        button(buffer, left, 37, 46, 3, "BELI TELUR MISTERI  " + Pet.EGG_PRICE + " gold [1]",
            ColorPalette.HIGHLIGHT, InputAction.OPTION_1);
        buffer.drawText(left + 50, 38, clip(statusBanner, 58), ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        button(buffer, w - left - 24, 37, 24, 3, "KEMBALI [Esc]", ColorPalette.DANGER, InputAction.CANCEL);
    }

    /** Gambar pet 22x9 sel; dim > 0 meredupkan pet yang belum dimiliki. */
    private void petImage(ScreenBuffer buffer, Pet pet, int col, int row, double dim) {
        PixelCanvas c = new PixelCanvas(22, 9);
        c.clear(0x1C1630);
        PixelArt.sprite(c, PetArt.sprite(pet.ordinal()), 1, 1, 1, -1, 0.0);
        if (dim > 0) {
            for (int y = 0; y < c.height(); y++) {
                for (int x = 0; x < c.width(); x++) {
                    c.blend(x, y, 0x000000, dim);
                }
            }
        }
        c.flush(buffer, col, row);
    }

    /** Lambang 8x8 untuk tiap pencapaian, urut sesuai enum Achievement. */
    private static final String[][] EMBLEMS = {
        {"...##...", "...##...", "..####..", ".######.", "########", "########", ".######.", "..####.."}, // tetes darah
        {".######.", "########", "#..##..#", "#..##..#", "########", ".##..##.", ".######.", ".#.##.#."}, // tengkorak
        {"....###.", "...###..", "..###...", ".######.", "...###..", "..###...", ".##.....", ".#......"}, // petir
        {"########", "##.##.##", "##.##.##", "#......#", "##.##.##", ".#.##.#.", "..####..", "...##..."}, // perisai
        {"...#....", "...##...", "..###.#.", ".####.##", ".#######", "###..###", "##....##", ".##..##."}, // api
        {".##..##.", ".##..##.", "##....##", "##.##.##", "..####..", ".######.", ".######.", "..#..#.."}, // jejak
        {"......##", ".....###", "....###.", "#..###..", ".####...", "..##....", ".####...", "##..#..."}, // pedang
        {"......##", "......##", "....####", "....####", "..######", "..######", "########", "########"}, // tangga
        {"#......#", "##....##", "########", "#..##..#", "########", "########", ".#.##.#.", "..####.."}, // iblis
        {"#..##..#", "#..##..#", "##.##.##", "########", "########", "########", "........", "########"}  // mahkota
    };

    private void medal(ScreenBuffer buffer, int col, int row, int index, boolean unlocked) {
        PixelCanvas c = medalBase();
        String[] art = EMBLEMS[index];
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                if (art[y].charAt(x) == '#') c.set(6 + x, 6 + y, 0xFFF1C4);
            }
        }
        if (!unlocked) dim(c);
        c.flush(buffer, col, row);
    }

    private static void dim(PixelCanvas c) {
        for (int y = 0; y < c.height(); y++) {
            for (int x = 0; x < c.width(); x++) c.blend(x, y, 0x1C1630, 0.6);
        }
    }

    private void renderShop(ScreenBuffer buffer) {
        if (renderMode != RenderMode.PLAIN_ASCII && buffer.getWidth() >= 146 && buffer.getHeight() >= 42) {
            if (weaponShop) {
                renderWeaponShop(buffer);
                return;
            }
            renderShopCards(buffer);
            button(buffer, 100, 1, 30, 1, "TOKO SENJATA >", ColorPalette.HIGHLIGHT, InputAction.RIGHT);
            return;
        }
        int bw = Math.min(76, buffer.getWidth() - 2);
        int x = (buffer.getWidth() - bw) / 2;
        int y = Math.max(0, (buffer.getHeight() - 22) / 2);
        buffer.fillRect(x, y, bw, 22, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(x, y, bw, 22, "TOKO PET  |  Gold: " + player.getGold(), ColorPalette.HIGHLIGHT, renderMode);
        button(buffer, x + 3, y + 1, 40, 3, "BELI TELUR MISTERI - " + Pet.EGG_PRICE + " gold [1]",
            ColorPalette.HIGHLIGHT, InputAction.OPTION_1);
        button(buffer, x + bw - 19, y + 1, 16, 3, "TUTUP [Esc]", ColorPalette.DANGER, InputAction.CANCEL);
        InputAction[] picks = {InputAction.OPTION_2, InputAction.OPTION_3, InputAction.OPTION_4,
            InputAction.OPTION_5, InputAction.OPTION_6, InputAction.OPTION_7};
        for (Pet pet : Pet.values()) {
            boolean owned = player.getPets().contains(pet);
            String mark = player.getActivePet() == pet ? "AKTIF" : owned ? "PAKAI" : "belum";
            button(buffer, x + 3, y + 4 + pet.ordinal(), bw - 6, 1, String.format("[%d] %-18s %-10s %2d%%  ATK %2d  %s",
                    pet.ordinal() + 2, pet.getTitle(), pet.getRarity(), pet.getChance(), pet.getDamage(), mark),
                player.getActivePet() == pet ? ColorPalette.HIGHLIGHT : owned ? ColorPalette.SUCCESS : ColorPalette.MUTED,
                picks[pet.ordinal()]);
        }
        Pet shown = player.getActivePet();
        if (shown != null && renderMode != RenderMode.PLAIN_ASCII) {
            PixelCanvas c = new PixelCanvas(22, 9);
            c.clear(0x100C1C);
            PixelArt.sprite(c, PetArt.sprite(shown.ordinal()), 1, 1, 1, -1, 0.0);
            c.flush(buffer, x + (bw - 22) / 2, y + 11);
        }
        buffer.drawText(x + 3, y + 20, statusBanner, ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    public boolean isAwaitingChoice() { return pendingMonster != null; }

    private void resetEncounters() {
        shopOpen = false;
        pendingMonster = null;
        engagedMonster = null;
        escaped.clear();
    }

    private static final int[][] STEPS = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};

    private boolean offerFight(int x, int y) {
        pendingMonster = new int[]{x, y};
        soundManager.playEncounter();
        statusBanner = "Monster di depanmu! [1] Lawan  [2] Kabur";
        return true;
    }

    private boolean detectMonster() {
        int px = worldMap.getPlayerX();
        int py = worldMap.getPlayerY();
        Set<String> near = new HashSet<>();
        for (int[] s : STEPS) {
            near.add((px + s[0]) + ":" + (py + s[1]));
        }
        escaped.retainAll(near);
        for (int[] s : STEPS) {
            int x = px + s[0];
            int y = py + s[1];
            if (worldMap.isMonster(x, y) && !escaped.contains(x + ":" + y)) {
                return offerFight(x, y);
            }
        }
        return false;
    }

    private void handleChoiceInput(InputAction action) {
        int[] m = pendingMonster;
        if (action == InputAction.OPTION_1 || action == InputAction.CONFIRM) {
            pendingMonster = null;
            engagedMonster = m;
            beginEncounter(worldMap.getBossIdAt(m[0], m[1])
                .map(enemyFactory::createBoss)
                .orElseGet(() -> enemyFactory.createRandom(random)));
        } else if (action == InputAction.OPTION_2 || action == InputAction.CANCEL) {
            pendingMonster = null;
            escaped.add(m[0] + ":" + m[1]);
            soundManager.playStep();
            statusBanner = "Kamu kabur. Monsternya masih ada di sana.";
            dirty = true;
        }
    }

    private void handleMainMenuInput(InputAction action) {
        switch (action) {
            case OPTION_1, CONFIRM -> {
                soundManager.playMenuSelect();
                if (config.isPromptPlayerName()) {
                    nameDraft.setLength(0);
                    nameEntryOpen = true;
                    dirty = true;
                } else {
                    startNewGameWithName("Hero");
                }
            }
            case OPTION_2 -> {
                soundManager.playMenuSelect();
                try {
                    if (saveManager.load(player, worldMap, bayesianEstimator, difficultyController, codex)) {
                        this.runStartedAt = System.currentTimeMillis();
                        resetEncounters();
                        player.setPowerBuff(0);
                        codex.recordWeapon(player.getEquippedWeapon());
                        for (Pet p : player.getPets()) {
                            codex.recordPetHatched(p);
                        }
                        this.statusBanner = "Permainan dimuat (" + worldMap.getStageName() + ").";
                        transitionTo(GameState.EXPLORATION);
                    } else {
                        this.statusBanner = "Belum ada simpanan. Tekan [1] untuk main baru.";
                        dirty = true;
                    }
                } catch (IOException e) {
                    this.statusBanner = "Gagal memuat: " + e.getMessage();
                    dirty = true;
                }
            }
            default -> {}
        }
    }

    private void handleExplorationInput(InputAction action) {
        if (shopOpen) {
            handleShopInput(action);
            return;
        }
        if (pendingMonster != null) {
            if (action == InputAction.OPTION_1 || action == InputAction.CONFIRM
                || action == InputAction.OPTION_2 || action == InputAction.CANCEL) {
                handleChoiceInput(action);
                return;
            }
            // Allow movement and other exploration actions without freezing the player!
            pendingMonster = null;
            dirty = true;
        }
        if (action == InputAction.OPEN_SHOP) {
            shopOpen = true;
            statusBanner = "Selamat datang di Toko! Panah kiri/kanan: pet atau senjata.";
            dirty = true;
            return;
        }
        int dx = 0;
        int dy = 0;
        switch (action) {
            case UP -> dy = -1;
            case DOWN -> dy = 1;
            case LEFT -> dx = -1;
            case RIGHT -> dx = 1;
            case OPEN_INVENTORY -> {
                statusBanner = "Pilih barang dengan klik atau tombol angka.";
                soundManager.playMenuSelect();
                transitionTo(GameState.INVENTORY);
                return;
            }
            case SAVE_GAME -> {
                try {
                    saveManager.save(player, worldMap, bayesianEstimator, difficultyController, codex);
                    soundManager.playHeal();
                    statusBanner = "Permainan & Kodeks berhasil disimpan.";
                } catch (IOException e) {
                    statusBanner = "Gagal menyimpan: " + e.getMessage();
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

        int tx = worldMap.getPlayerX() + dx;
        int ty = worldMap.getPlayerY() + dy;
        if (worldMap.isMonster(tx, ty)) {
            offerFight(tx, ty);
            dirty = true;
            return;
        }
        if (dx > 0 && worldMap.getTile(tx, ty) == WorldMap.Tile.PORTAL && worldMap.isBossAlive() && !unlockAllStageDoors) {
            statusBanner = "Portal terkunci! Kalahkan bos stage ini dulu.";
            dirty = true;
            return;
        }

        if (worldMap.movePlayer(dx, dy)) {
            dirty = true;
            if (worldMap.tryUsePortal()) {
                refreshWorldDirector();
                worldMap.prepareStageWithDirector(worldMap.getCurrentStage(), directorPlan);
                escaped.clear();
                soundManager.playEncounter();
                statusBanner = "Masuk " + worldMap.getStageName() + "! [" + directorPlan.mode().getDisplayName() + "]";
                announceAchievements(codex.recordStageReached(worldMap.getCurrentStage()));
                return;
            }
            if (worldMap.isOnShrine()) {
                player.fullRestore();
                soundManager.playHeal();
                statusBanner = "Healing Shrine memulihkan HP & MP penuh!";
            } else if (worldMap.collectTreasureIfPresent()) {
                grantChestLoot();
            } else {
                soundManager.playStep();
                statusBanner = worldMap.getStageName() + " | [P] Toko Pet  [I] Inventory  [V] Save  [M] Mode  [N] Sound";
            }
            detectMonster();
        }
    }

    /** Zirah langsung dipakai kalau lebih kuat dari yang sekarang. */
    private void upgradeArmor(Armor armor) {
        if (armor.getDefenseBonus() > player.getEquippedArmor().getDefenseBonus()) {
            player.equipArmor(armor);
        }
    }

    private void grantChestLoot() {
        refreshWorldDirector();
        DifficultyProfile profile = difficultyController.getCurrentProfile();
        DifficultyTier tier = profile.getTier();
        double scale = profile.scalarLevel();

        int baseGold = 30 + random.nextInt(25);
        int bonusGold = (int) Math.round(baseGold * scale * directorPlan.lootGoldMultiplier()) + (worldMap.getCurrentStage() * 20);
        int bonusXp = (int) Math.round((20 + worldMap.getCurrentStage() * 15) * scale);
        player.grantRewards(bonusXp, bonusGold);

        StringBuilder rewardDesc = new StringBuilder();
        rewardDesc.append("Peti [").append(tier.getDisplayName()).append("]! +")
            .append(bonusGold).append(" Gold, +").append(bonusXp).append(" XP");

        Potion primaryPotion = switch (tier) {
            case NOOB, AMATEUR -> random.nextBoolean() ? Potion.healthPotion() : Potion.manaPotion();
            case SKILLED, PRO -> random.nextBoolean() ? Potion.greaterHealthPotion() : Potion.elixirOfClarity();
            case ADVANCED, EXTREME -> random.nextBoolean() ? Potion.elixirOfClarity() : Potion.heroicDraught();
            case DEMONIC, APOLLYON -> Potion.heroicDraught();
        };
        player.getInventory().addItem(primaryPotion, 1 + directorPlan.bonusRecoveryPotions());
        rewardDesc.append(", +").append(primaryPotion.getName());
        if (directorPlan.bonusRecoveryPotions() > 0) {
            rewardDesc.append(" x").append(1 + directorPlan.bonusRecoveryPotions()).append(" (Bantuan)");
        }
        player.getInventory().addItem(Potion.magicPower(), 1);
        rewardDesc.append(", +Magic Power");

        if (tier.ordinal() >= DifficultyTier.PRO.ordinal()) {
            Potion bonusPot = Potion.elixirOfClarity();
            player.getInventory().addItem(bonusPot, 1);
            rewardDesc.append(" & ").append(bonusPot.getName());
        }

        // Tiap peti: satu senjata yang belum dimiliki, dan zirah naik satu level.
        List<Weapon> pool = Weapon.chestPool();
        pool.removeIf(wpn -> player.getInventory().getQuantity(wpn.getId()) > 0
            || wpn.getId().equals(player.getEquippedWeapon().getId()));
        String gear = "";
        int level = HeroLook.armorLevel(player.getEquippedArmor().getId());
        // Acak: zirah atau senjata. Tingkat Apollyon selalu memberi senjata.
        boolean giveArmor = level < 3 && tier != DifficultyTier.APOLLYON && (pool.isEmpty() || random.nextInt(100) < 40);
        if (!giveArmor && !pool.isEmpty()) {
            Weapon found = pool.get(random.nextInt(pool.size()));
            // Tingkat tertinggi selalu memberi Mythril Fang lebih dulu.
            if (tier == DifficultyTier.APOLLYON && player.getInventory().getQuantity("mythril_fang") == 0
                    && !"mythril_fang".equals(player.getEquippedWeapon().getId())) {
                found = Weapon.mythrilFang();
            }
            player.getInventory().addItem(found, 1);
            codex.recordWeapon(found);
            gear = "Dapat " + found.getName() + " (pasang di Tas [I])! ";
        }
        if (giveArmor) {
            upgradeArmor(level == 1 ? Armor.knightPlate() : Armor.obsidianMail());
            gear += "Armor naik ke Lv." + (level + 1) + "! ";
        }
        rewardDesc.insert(0, gear);

        if (tier.ordinal() >= DifficultyTier.ADVANCED.ordinal()
            && directorPlan.mode() != AdaptiveWorldDirector.DirectiveMode.UJIAN_APOLLYON) {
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
        activeEnemy.scaleForStage(worldMap.getCurrentStage());
        if (activeEnemy.getElement() == Element.NEUTRAL) {
            activeEnemy.setElement(Element.ofTheme(worldMap.getTheme()));
        }
        if (activeEnemy.isBoss()) {
            activeEnemy.rename(BossArt.name(worldMap.getTheme()));
        }

        combatEngine.startEncounter(player, activeEnemy);
        this.activeEncounterTelemetry = new EncounterTelemetry(activeEnemy.getArchetypeId());
        this.previousEnemyIntent = null;
        this.combatSubMenu = CombatSubMenu.ROOT;
        this.combatVisual.reset();
        this.pendingBattleIntro = true;
        this.combatVisual.setSpeechBubbles(
            CombatDialogue.generatePlayerLine(CombatDialogue.PlayerContext.OPENING, random),
            CombatDialogue.generateEnemyLine(activeEnemy, CombatDialogue.randomOpeningMood(activeEnemy, random), random)
        );
        this.combatLog.clear();
        String tierName = profile.getTier().getDisplayName();
        String elemInfo = "Elemen: " + activeEnemy.getElement().label
            + " (Lemah: " + ElementalAffinity.weaknessHint(activeEnemy.getElement()) + ")";
        if (activeEnemy.isBoss()) {
            pushLog(String.format("BOS MITOLOGI: %s (%s) menghadang! [%s %.2fx] %s",
                activeEnemy.getName(), activeEnemy.getTitle(), tierName, profile.scalarLevel(), elemInfo));
        } else {
            pushLog(String.format("%s menghadang! [%s %.2fx] %s",
                activeEnemy.getName(), tierName, profile.scalarLevel(), elemInfo));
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
        CombatResult result = autoPerfectCheat
            ? combatEngine.executeTurn(player, activeEnemy, action, 1.65, true, true)
            : combatEngine.executeTurn(player, activeEnemy, action);
        if (autoPerfectCheat && result.getEnemyIntent() != null && !result.getEnemyIntent().isDefensive()) {
            recordInteractiveParryOutcome(true);
        }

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
        if (combatEngine.isLastTurnSuperEffective()) {
            announceAchievements(codex.recordSuperEffectiveHit());
        }
        if (result.getEnemyIntent() != null) {
            String reason = combatEngine.getLastEnemyDecisionReason();
            telemetry.recordAiDecision(activeEnemy.getName(), result.getEnemyIntent(), reason);
        }
        previousEnemyIntent = result.getEnemyIntent();
        updateCombatSpeechBubbles(action, result);

        if (result.isEncounterOver()) {
            player.setPowerBuff(0);
            boolean victory = result.getStatus() == CombatResult.Status.PLAYER_VICTORY;
            boolean fled = result.getStatus() == CombatResult.Status.FLED;
            activeEncounterTelemetry.finish(victory, fled, player.getHpRatio(), player.getMpRatio());
            telemetry.recordEncounter(activeEncounterTelemetry);

            if (!fled) {
                bayesianEstimator.updateFromEncounter(activeEncounterTelemetry);
                difficultyController.update(bayesianEstimator.getCurrentModel(), victory, player.getHpRatio());
                telemetry.recordSkillSnapshot(
                    activeEnemy.getName(),
                    victory,
                    bayesianEstimator.getCurrentModel(),
                    difficultyController.getCurrentProfile()
                );
                recentDefeats = victory ? 0 : recentDefeats + 1;
                refreshWorldDirector();
            }

            if (engagedMonster != null) {
                if (victory) {
                    worldMap.clearTile(engagedMonster[0], engagedMonster[1]);
                } else if (fled) {
                    escaped.add(engagedMonster[0] + ":" + engagedMonster[1]);
                }
                engagedMonster = null;
            }

            if (victory) {
                runKills++;
                if (activeEnemy.isBoss()) {
                    runBossesDefeated++;
                }
                List<Achievement> unlocked = codex.recordEnemyDefeated(
                    activeEnemy, difficultyController.getCurrentProfile().getTier());
                String bossLootMsg = handleBossVictoryDrops();
                soundManager.playVictory();
                if (activeEnemy.isBoss()) {
                    recordCurrentRunToLeaderboard("VICTORY");
                }
                if ("minotaur".equals(activeEnemy.getArchetypeId())) {
                    labyrinthConquered = true;
                    statusBanner = "KEMENANGAN LEGENDARIS! Portal ke stage berikutnya terbuka!" + bossLootMsg;
                } else {
                    statusBanner = "Menang melawan " + activeEnemy.getName() + "!" + bossLootMsg;
                }
                announceAchievements(unlocked);
                transitionTo(GameState.VICTORY);
            } else if (fled) {
                statusBanner = "Escaped safely back to exploration.";
                transitionTo(GameState.EXPLORATION);
            } else {
                recordCurrentRunToLeaderboard("GAME OVER");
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
        Weapon reward = null;
        Ability skill = null;
        switch (worldMap.getTheme()) {
            case 0 -> { reward = Weapon.dragonBlade(); skill = com.adaptiverpg.combat.AbilityCatalog.dragonSlash(); }
            case 1 -> { reward = Weapon.frostSpear(); skill = com.adaptiverpg.combat.AbilityCatalog.iceStorm(); }
            case 2 -> { reward = Weapon.godSword(); skill = com.adaptiverpg.combat.AbilityCatalog.meteor(); }
            case 3 -> { reward = Weapon.venomFang(); skill = com.adaptiverpg.combat.AbilityCatalog.venomBurst(); }
            case 4 -> { reward = Weapon.shadowScythe(); skill = com.adaptiverpg.combat.AbilityCatalog.shadowReaper(); }
            case 5 -> { reward = Weapon.crystalLance(); skill = com.adaptiverpg.combat.AbilityCatalog.crystalRain(); }
            case 6 -> { reward = Weapon.stormBlade(); skill = com.adaptiverpg.combat.AbilityCatalog.thunderStrike(); }
            case 7 -> { reward = Weapon.voidEdge(); skill = com.adaptiverpg.combat.AbilityCatalog.voidNova(); }
            default -> { }
        }
        String epic = "";
        if (reward != null) {
            player.getInventory().addItem(player.getEquippedWeapon(), 1);
            player.equipWeapon(reward);
            player.learnAbility(skill);
            codex.recordWeapon(reward);
            epic = " LEGENDARIS: " + reward.getName() + " + jurus " + skill.getName() + "!";
        }
        return epic + switch (activeEnemy.getArchetypeId()) {
            case "cerberus" -> {
                player.getInventory().addItem(Weapon.steelBlade(), 1);
                codex.recordWeapon(Weapon.steelBlade());
                player.getInventory().addItem(Potion.greaterHealthPotion(), 1);
                yield " Jarahan: Steel Blade & Greater HP Potion!";
            }
            case "medusa" -> {
                upgradeArmor(Armor.knightPlate());
                player.getInventory().addItem(Potion.elixirOfClarity(), 1);
                yield " Jarahan: Knight Plate & Elixir of Clarity!";
            }
            case "hydra" -> {
                player.getInventory().addItem(Weapon.runicGreatsword(), 1);
                codex.recordWeapon(Weapon.runicGreatsword());
                player.getInventory().addItem(Potion.greaterHealthPotion(), 1);
                yield " Jarahan: Runic Greatsword & Greater HP Potion!";
            }
            case "chimera" -> {
                upgradeArmor(Armor.obsidianMail());
                player.getInventory().addItem(Potion.elixirOfClarity(), 1);
                yield " Jarahan: Obsidian Mail & Elixir of Clarity!";
            }
            case "cyclops" -> {
                player.getInventory().addItem(Weapon.aegisSpear(), 1);
                codex.recordWeapon(Weapon.aegisSpear());
                player.getInventory().addItem(Potion.heroicDraught(), 1);
                yield " Jarahan: Aegis Spear & Heroic Draught!";
            }
            case "minotaur" -> {
                player.getInventory().addItem(Weapon.mythrilFang(), 1);
                codex.recordWeapon(Weapon.mythrilFang());
                upgradeArmor(Armor.minotaurAegis());
                yield " Jarahan: Mythril Fang & Minotaur Aegis!";
            }
            default -> "";
        };
    }

    private boolean bagShowsGear;
    private int bagPage;

    private List<Inventory.Slot> bagItems() {
        return bagShowsGear ? player.getInventory().getGearItems() : player.getInventory().getConsumables();
    }

    private void handleInventoryInput(InputAction action) {
        if (action == InputAction.CANCEL || action == InputAction.OPEN_INVENTORY) {
            soundManager.playMenuSelect();
            transitionTo(GameState.EXPLORATION);
            return;
        }
        if (action == InputAction.LEFT || action == InputAction.RIGHT) {
            bagShowsGear = !bagShowsGear;
            bagPage = 0;
            dirty = true;
            return;
        }
        if (action == InputAction.UP || action == InputAction.DOWN) {
            int pages = Math.max(1, (bagItems().size() + 8) / 9);
            bagPage = (bagPage + (action == InputAction.DOWN ? 1 : pages - 1)) % pages;
            dirty = true;
            return;
        }
        int idx = optionIndex(action);
        if (idx < 0) {
            return;
        }
        List<Inventory.Slot> potions = bagShowsGear ? List.of() : player.getInventory().getConsumables();
        if (idx < potions.size()) {
            Potion potion = (Potion) potions.get(idx).item();
            if (player.getInventory().removeItem(potion.getId(), 1)) {
                if ("magic_power".equals(potion.getId())) {
                    player.setPowerBuff(10);
                }
                int hp = player.heal(potion.getHpRestore());
                int mp = player.restoreMp(potion.getMpRestore());
                soundManager.playHeal();
                statusBanner = String.format("Used %s (+%d HP, +%d MP).", potion.getName(), hp, mp);
                dirty = true;
            }
            return;
        }
        int gearIdx = bagShowsGear ? bagPage * 9 + idx : idx - potions.size();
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

    private record Button(int x, int y, int w, int h, InputAction action) {}
    private final List<Button> buttons = new ArrayList<>();

    /** Draws a clickable button; h = 3 gives a padded pill with half-block edges. */
    private void button(ScreenBuffer buffer, int x, int y, int w, int h, String label, TextColor color, InputAction action) {
        TextColor ink = ColorPalette.BG_DEFAULT;
        if (renderMode == RenderMode.PLAIN_ASCII) {
            buffer.drawText(x, y + h / 2, clip("< " + label + " >", w), color, ink);
        } else {
            int mid = y + h / 2;
            // Lempeng batu dungeon: warna aksi hanya jadi semburat dan lis tepi.
            TextColor face = tint(color, 0.28);
            if (h >= 3) {
                buffer.fillRect(x, y, w, 1, '\u2584', tint(color, 0.85), ink);
                buffer.fillRect(x, y + 2, w, 1, '\u2580', tint(color, 0.50), ink);
            }
            buffer.fillRect(x, mid, w, 1, ' ', ink, face);
            buffer.setCell(x, mid, '\u258C', color, face);
            buffer.setCell(x + w - 1, mid, '\u2590', color, face);
            String text = clip(label, w - 2);
            buffer.drawText(x + Math.max(0, (w - text.length()) / 2), mid, text, ColorPalette.FG_DEFAULT, face);
        }
        buttons.add(new Button(x, y, w, h, action));
    }

    /** Mencampur warna aksen dengan warna batu gelap. */
    private static TextColor tint(TextColor accent, double amount) {
        java.awt.Color a = accent.toColor();
        return new TextColor.RGB(
            (int) (46 + (a.getRed() - 46) * amount),
            (int) (38 + (a.getGreen() - 38) * amount),
            (int) (54 + (a.getBlue() - 54) * amount));
    }

    /** What a mouse click at this cell means. While a timing meter runs, any click is the strike. */
    public InputAction actionAt(int col, int row) {
        if (combatVisual.timingBarActive || combatVisual.enemySliderActive || combatVisual.parryWindowActive) {
            return InputAction.TIMED_ACTION;
        }
        for (int i = buttons.size() - 1; i >= 0; i--) {
            Button b = buttons.get(i);
            if (col >= b.x() && col < b.x() + b.w() && row >= b.y() && row < b.y() + b.h()) {
                return b.action();
            }
        }
        return InputAction.NONE;
    }

    public void renderToBuffer(ScreenBuffer buffer) {
        buttons.clear();
        buffer.clear();
        switch (state) {
            case MAIN_MENU -> {
                if (renderMode != RenderMode.PLAIN_ASCII && buffer.getWidth() >= 120 && buffer.getHeight() >= 40) {
                    renderGameMenu(buffer);
                    break;
                }
                renderMainMenu(buffer);
                int x = Math.max(1, buffer.getWidth() / 2 - 30);
                button(buffer, x, buffer.getHeight() - 5, 28, 3, "MAIN BARU [1]", ColorPalette.HIGHLIGHT, InputAction.OPTION_1);
                button(buffer, x + 32, buffer.getHeight() - 5, 28, 3, "LANJUTKAN [2]", ColorPalette.SUCCESS, InputAction.OPTION_2);
            }
            case EXPLORATION -> {
                renderExploration(buffer);
                if (pendingMonster != null) {
                    renderChoiceBox(buffer);
                } else if (shopOpen) {
                    buttons.clear();
                    renderShop(buffer);
                }
            }
            case COMBAT -> renderCombat(buffer);
            case INVENTORY -> renderInventory(buffer);
            case VICTORY -> renderVictory(buffer);
            case GAME_OVER -> renderGameOver(buffer);
        }
        if (nameEntryOpen) {
            buttons.clear();
            renderNameEntry(buffer);
        } else if (adminMenuOpen) {
            buttons.clear();
            renderAdminMenu(buffer);
        } else if (telemetryDashboardOpen) {
            buttons.clear();
            if (telemetryDetailOpen) {
                renderTelemetryDashboard(buffer);
            } else {
                renderTelemetrySummary(buffer);
            }
        } else if (codexOpen) {
            buttons.clear();
            renderCodex(buffer);
        } else if (leaderboardOpen) {
            buttons.clear();
            renderLeaderboard(buffer);
        }
    }

    private void handleAdminInput(InputAction action) {
        dirty = true;
        if (action == InputAction.CANCEL || action == InputAction.OPEN_ADMIN) {
            adminMenuOpen = false;
            soundManager.playMenuSelect();
            return;
        }
        switch (action) {
            case OPTION_1 -> {
                boolean next = !player.isGodMode();
                player.setGodMode(next);
                soundManager.playLevelUp();
                adminMessage = "Mode Dewa (God Mode): " + (next ? "AKTIF (kebal damage & MP tak terbatas)" : "MATI");
            }
            case OPTION_2 -> {
                grantAllGameItems();
                soundManager.playLevelUp();
                adminMessage = "Semua senjata, zirah, ramuan (x9), pet (6/6), jurus bos, & +9999 Gold diberikan!";
            }
            case OPTION_3 -> {
                unlockAllStageDoors = !unlockAllStageDoors;
                soundManager.playMenuSelect();
                adminMessage = "Buka Semua Pintu Stage: " + (unlockAllStageDoors ? "AKTIF (bebas masuk portal mana saja)" : "MATI");
            }
            case OPTION_4 -> {
                autoPerfectCheat = !autoPerfectCheat;
                soundManager.playMenuSelect();
                adminMessage = "Serangan & Parry Selalu Sempurna: " + (autoPerfectCheat ? "AKTIF" : "MATI");
            }
            case LEFT -> {
                adminTargetStage = Math.max(0, adminTargetStage - 1);
                adminMessage = "Target pindah stage: Stage " + (adminTargetStage + 1) + " (tekan [5] / Enter untuk lompat).";
            }
            case RIGHT -> {
                adminTargetStage = Math.min(98, adminTargetStage + 1);
                adminMessage = "Target pindah stage: Stage " + (adminTargetStage + 1) + " (tekan [5] / Enter untuk lompat).";
            }
            case OPTION_5, CONFIRM -> {
                teleportToStage(adminTargetStage);
            }
            default -> { }
        }
    }

    private void grantAllGameItems() {
        player.grantRewards(0, 9999);
        for (Weapon wpn : Weapon.allCatalogWeapons()) {
            if (!wpn.getId().equals(player.getEquippedWeapon().getId())
                && player.getInventory().getQuantity(wpn.getId()) == 0) {
                player.getInventory().addItem(wpn, 1);
            }
            codex.recordWeapon(wpn);
        }
        for (Armor arm : List.of(Armor.ironArmor(), Armor.knightPlate(), Armor.obsidianMail(), Armor.minotaurAegis())) {
            if (!arm.getId().equals(player.getEquippedArmor().getId())
                && player.getInventory().getQuantity(arm.getId()) == 0) {
                player.getInventory().addItem(arm, 1);
            }
        }
        upgradeArmor(Armor.minotaurAegis());
        for (Potion pot : List.of(
            Potion.healthPotion(), Potion.greaterHealthPotion(), Potion.manaPotion(),
            Potion.elixirOfClarity(), Potion.heroicDraught(), Potion.magicPower())) {
            player.getInventory().addItem(pot, 9);
        }
        for (Pet pet : Pet.values()) {
            player.addPet(pet);
            codex.recordPetHatched(pet);
        }
        if (player.getActivePet() == null) {
            player.setActivePet(Pet.NAGA_API);
        }
        for (Ability skill : List.of(
            com.adaptiverpg.combat.AbilityCatalog.dragonSlash(),
            com.adaptiverpg.combat.AbilityCatalog.iceStorm(),
            com.adaptiverpg.combat.AbilityCatalog.meteor(),
            com.adaptiverpg.combat.AbilityCatalog.thunderStrike(),
            com.adaptiverpg.combat.AbilityCatalog.voidNova())) {
            player.learnAbility(skill);
        }
    }

    private void teleportToStage(int targetStage) {
        int safeStage = Math.max(0, targetStage);
        this.unlockAllStageDoors = true;
        refreshWorldDirector();
        worldMap.prepareStageWithDirector(safeStage, directorPlan);
        worldMap.setStage(safeStage, 2, 4);
        escaped.clear();
        pendingMonster = null;
        engagedMonster = null;
        adminMenuOpen = false;
        soundManager.playEncounter();
        codex.recordStageReached(safeStage);
        statusBanner = "Pindah langsung ke " + worldMap.getStageName() + "!";
        if (state != GameState.EXPLORATION) {
            if (state.canTransitionTo(GameState.EXPLORATION)) {
                transitionTo(GameState.EXPLORATION);
            } else {
                this.state = GameState.EXPLORATION;
            }
        }
        dirty = true;
    }

    /**
     * Menu Admin tersembunyi (hanya muncul ketika pemain menekan tombol ',').
     */
    private void renderAdminMenu(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        int bw = Math.min(84, Math.max(54, w - 6));
        int bh = Math.min(22, Math.max(17, h - 4));
        int x = (w - bw) / 2;
        int y = Math.max(1, (h - bh) / 2);

        buffer.fillRect(x, y, bw, bh, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(x, y, bw, bh, "PANEL ADMIN - DAFTAR CHEAT TERSEMBUNYI", ColorPalette.ARCANE, renderMode);

        button(buffer, x + bw - 19, y + 1, 16, 1, "TUTUP [,/Esc]", ColorPalette.DANGER, InputAction.CANCEL);
        buffer.drawText(x + 3, y + 1, "Aktifkan atau matikan cheat di bawah ini:", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);

        String godState = player.isGodMode() ? "[AKTIF]" : "[MATI] ";
        button(buffer, x + 3, y + 3, bw - 6, 1,
            "[1] Mode Dewa (God Mode - Kebal Damage & MP Penuh)   " + godState,
            player.isGodMode() ? ColorPalette.SUCCESS : ColorPalette.HIGHLIGHT, InputAction.OPTION_1);

        button(buffer, x + 3, y + 5, bw - 6, 1,
            "[2] Dapatkan Semua Item (Senjata, Zirah, Ramuan, Pet 6/6, +9999G)",
            ColorPalette.HIGHLIGHT, InputAction.OPTION_2);

        String doorState = unlockAllStageDoors ? "[AKTIF]" : "[MATI] ";
        button(buffer, x + 3, y + 7, bw - 6, 1,
            "[3] Buka Semua Pintu Portal Stage (Tanpa Kalahkan Bos) " + doorState,
            unlockAllStageDoors ? ColorPalette.SUCCESS : ColorPalette.BORDER, InputAction.OPTION_3);

        String perfState = autoPerfectCheat ? "[AKTIF]" : "[MATI] ";
        button(buffer, x + 3, y + 9, bw - 6, 1,
            "[4] Serangan & Parry Selalu Sempurna (Auto-Perfect)    " + perfState,
            autoPerfectCheat ? ColorPalette.SUCCESS : ColorPalette.BORDER, InputAction.OPTION_4);

        buffer.drawText(x + 3, y + 11, "Lompat ke Pintu Stage Mana Saja (Kiri/Kanan pilih stage):",
            ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        button(buffer, x + 3, y + 12, 16, 1, "< STAGE - [A]", ColorPalette.BORDER, InputAction.LEFT);
        button(buffer, x + 21, y + 12, Math.max(20, bw - 42), 1,
            "[5] LOMPAT KE STAGE " + (adminTargetStage + 1), ColorPalette.ARCANE, InputAction.OPTION_5);
        button(buffer, x + bw - 19, y + 12, 16, 1, "STAGE + [D] >", ColorPalette.BORDER, InputAction.RIGHT);

        buffer.drawText(x + 3, y + bh - 3, clip(adminMessage, bw - 6), ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void handleCodexInput(InputAction action) {
        dirty = true;
        if (action == InputAction.CANCEL || action == InputAction.OPEN_CODEX) {
            codexOpen = false;
            soundManager.playMenuSelect();
            return;
        }
        switch (action) {
            case OPTION_1 -> { codexTab = 0; codexPage = 0; soundManager.playMenuSelect(); }
            case OPTION_2 -> { codexTab = 1; codexPage = 0; soundManager.playMenuSelect(); }
            case OPTION_3 -> { codexTab = 2; codexPage = 0; soundManager.playMenuSelect(); }
            case OPTION_4 -> { codexTab = 3; codexPage = 0; soundManager.playMenuSelect(); }
            case LEFT -> { codexTab = (codexTab + 3) % 4; codexPage = 0; soundManager.playMenuSelect(); }
            case RIGHT -> { codexTab = (codexTab + 1) % 4; codexPage = 0; soundManager.playMenuSelect(); }
            case UP, SCROLL_UP -> { codexPage = Math.max(0, codexPage - 1); }
            case DOWN, SCROLL_DOWN -> { codexPage++; }
            default -> { }
        }
    }

    /**
     * Layar Bestiari & Kodeks Koleksi (Senjata, Pet 6/6, Bos Mitologi, Pencapaian) dalam Bahasa Indonesia.
     */
    private void renderCodex(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.fillRect(0, 0, w, h, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(0, 0, w, h,
            "BESTIARI & KODEKS KOLEKSI  |  Kelengkapan: " + codex.getOverallCompletionPercent() + "%",
            ColorPalette.HIGHLIGHT, renderMode);
        button(buffer, Math.max(2, w - 20), 1, 18, 1, "TUTUP [C/Esc]", ColorPalette.DANGER, InputAction.CANCEL);

        String[] tabLabels = {
            "[1] SENJATA (" + codex.getDiscoveredWeapons().size() + "/" + Codex.weaponCatalog().size() + ")",
            "[2] PET (" + codex.getHatchedPets().size() + "/" + Pet.values().length + ")",
            "[3] BOS (" + codex.getBossDefeats().size() + "/" + Codex.bossCatalog().size() + ")",
            "[4] PENCAPAIAN (" + codex.getUnlockedAchievements().size() + "/" + Achievement.values().length + ")"
        };
        InputAction[] tabActions = {InputAction.OPTION_1, InputAction.OPTION_2, InputAction.OPTION_3, InputAction.OPTION_4};
        int tabW = Math.max(16, Math.min(30, (w - 10) / 4));
        for (int i = 0; i < 4; i++) {
            button(buffer, 3 + i * (tabW + 1), 2, tabW, 1, (codexTab == i ? "\u25B6 " : "") + tabLabels[i],
                codexTab == i ? ColorPalette.HIGHLIGHT : ColorPalette.STONE_DARK, tabActions[i]);
        }

        int bodyY = 4;
        int bodyH = Math.max(8, h - 7);
        buffer.drawStyledBox(2, bodyY, w - 4, bodyH, "DAFTAR KOLEKSI (Kiri/Kanan: Tab | Atas/Bawah: Gulir)", ColorPalette.BORDER, renderMode);

        switch (codexTab) {
            case 0 -> renderCodexWeapons(buffer, 4, bodyY + 1, w - 8, bodyH - 2);
            case 1 -> renderCodexPets(buffer, 4, bodyY + 1, w - 8, bodyH - 2);
            case 2 -> renderCodexBosses(buffer, 4, bodyY + 1, w - 8, bodyH - 2);
            default -> renderCodexAchievements(buffer, 4, bodyY + 1, w - 8, bodyH - 2);
        }

        buffer.drawText(3, h - 2, clip(String.format(
            "Statistik: Kill %d | Parry %d | Kelemahan Elemen %d | Bos Fase 2 %d | Stage Maks %d",
            codex.getTotalKills(), codex.getTotalParries(), codex.getSuperEffectiveHits(),
            codex.getPhaseTwoBossKills(), codex.getMaxStageReached() + 1), w - 6),
            ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
    }

    private void renderCodexWeapons(ScreenBuffer buffer, int x, int y, int w, int rows) {
        List<Weapon> all = Codex.weaponCatalog();
        if (renderMode != RenderMode.PLAIN_ASCII && w >= 120 && rows >= 33) {
            renderWeaponCards(buffer, x, y, w, rows, all);
            return;
        }
        boolean twoCols = w >= 96;
        int perCol = Math.max(1, rows - 1);
        int perPage = twoCols ? perCol * 2 : perCol;
        int pages = Math.max(1, (all.size() + perPage - 1) / perPage);
        codexPage = Math.min(codexPage, pages - 1);
        int start = codexPage * perPage;

        for (int i = 0; i < perPage && start + i < all.size(); i++) {
            Weapon wpn = all.get(start + i);
            boolean found = codex.getDiscoveredWeapons().contains(wpn.getId());
            int col = twoCols ? (i / perCol) : 0;
            int row = i % perCol;
            int drawX = x + col * (w / 2);
            int maxW = twoCols ? (w / 2 - 2) : w;
            Element el = Element.of(null, wpn.getId());
            String line = found
                ? String.format("[OK] %-18s ATK+%2d  CRIT %2d%%  [%s]",
                    wpn.getName(), wpn.getAttackBonus(), Math.round(wpn.getCritBonus() * 100), el.label)
                : String.format("[??] %-18s (Belum ditemukan)", "???");
            buffer.drawText(drawX, y + row, clip(line, maxW),
                found ? ColorPalette.SUCCESS : ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        }
        buffer.drawText(x, y + rows - 1, String.format("Halaman %d/%d  (Atas/Bawah untuk ganti halaman)", codexPage + 1, pages),
            ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    /** Kartu berlencana seperti tab Pencapaian; digulir per baris (codexPage = baris teratas). */
    private void renderWeaponCards(ScreenBuffer buffer, int x, int y, int w, int rows, List<Weapon> all) {
        int cw = Math.min(28, (w - 8) / 5);
        int totalRows = (all.size() + 4) / 5;
        int maxScroll = Math.max(0, totalRows - 2);
        codexPage = Math.min(codexPage, maxScroll);

        for (int i = codexPage * 5; i < Math.min(all.size(), (codexPage + 2) * 5); i++) {
            Weapon wpn = all.get(i);
            int cx = x + (i % 5) * (cw + 2);
            int cy = y + (i / 5 - codexPage) * 16;
            boolean found = codex.getDiscoveredWeapons().contains(wpn.getId());
            buffer.drawStyledBox(cx, cy, cw, 15, found ? "DITEMUKAN" : "TERKUNCI",
                found ? ColorPalette.HIGHLIGHT : ColorPalette.STONE_DARK, renderMode);
            weaponMedal(buffer, cx + (cw - 20) / 2, cy + 1, wpn.getId(), found);
            String name = clip(found ? wpn.getName() : "???", cw - 2);
            buffer.drawText(cx + Math.max(1, (cw - name.length()) / 2), cy + 10, name,
                found ? ColorPalette.HIGHLIGHT : ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            if (found) {
                buffer.drawText(cx + 2, cy + 11, clip("ATK +" + wpn.getAttackBonus() + "  Crit "
                    + Math.round(wpn.getCritBonus() * 100) + "%", cw - 4), ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
                buffer.drawText(cx + 2, cy + 12, clip("Elemen " + (Element.of(null, wpn.getId()) == Element.NEUTRAL ? "NETRAL" : Element.of(null, wpn.getId()).label), cw - 4),
                    ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            } else {
                buffer.drawText(cx + 2, cy + 11, clip("Belum ditemukan", cw - 4), ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            }
        }

        // Batang gulir di tepi kanan, lalu tombol naik/turun di baris bawah.
        int track = 31;
        int thumb = Math.max(3, track * 2 / Math.max(2, totalRows));
        int thumbY = maxScroll == 0 ? 0 : (track - thumb) * codexPage / maxScroll;
        for (int r = 0; r < track; r++) {
            boolean on = r >= thumbY && r < thumbY + thumb;
            buffer.setCell(x + w - 1, y + r, on ? '\u2588' : '\u2502',
                on ? ColorPalette.HIGHLIGHT : ColorPalette.STONE_DARK, ColorPalette.BG_DEFAULT);
        }
        int by = y + rows - 1;
        button(buffer, x, by, 16, 1, "\u25B2 NAIK", ColorPalette.BORDER, InputAction.UP);
        button(buffer, x + 18, by, 16, 1, "\u25BC TURUN", ColorPalette.BORDER, InputAction.DOWN);
        buffer.drawText(x + 36, by, String.format("Baris %d-%d dari %d  (Atas/Bawah atau roda mouse)",
                codexPage + 1, Math.min(totalRows, codexPage + 2), totalRows),
            ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void weaponMedal(ScreenBuffer buffer, int col, int row, String weaponId, boolean unlocked) {
        PixelCanvas c = medalBase();
        Sprite icon = HeroLook.weaponIcon(weaponId);
        PixelArt.sprite(c, icon, (20 - icon.getWidth()) / 2, (20 - icon.getHeight()) / 2, 1, -1, 0.0);
        if (!unlocked) dim(c);
        c.flush(buffer, col, row);
    }

    /** Pita dan cincin lencana, dipakai bersama oleh Pencapaian dan Senjata. */
    private static PixelCanvas medalBase() {
        PixelCanvas c = new PixelCanvas(20, 9);
        c.clear(0x1C1630);
        c.rect(4, 0, 4, 5, 0xB0303A);
        c.rect(12, 0, 4, 5, 0x3050B0);
        for (int y = 2; y < 18; y++) {
            for (int x = 2; x < 18; x++) {
                double d = Math.hypot(x - 9.5, y - 9.5);
                if (d <= 8) c.set(x, y, d > 6.3 ? (y < 10 ? 0xFFE08A : 0xB07A28) : 0x5A2E4E);
            }
        }
        return c;
    }

    private void renderCodexPets(ScreenBuffer buffer, int x, int y, int w, int rows) {
        boolean wideCards = renderMode != RenderMode.PLAIN_ASCII && w >= 120 && rows >= 22;
        if (wideCards) {
            int cw = 42;
            for (Pet pet : Pet.values()) {
                int i = pet.ordinal();
                int cx = x + (i % 3) * (cw + 2);
                int cy = y + (i / 3) * 14;
                boolean hatched = codex.getHatchedPets().contains(pet);
                buffer.drawStyledBox(cx, cy, cw, 13,
                    hatched ? pet.getTitle() + " [MENETAS]" : "??? [BELUM]",
                    hatched ? ColorPalette.SUCCESS : ColorPalette.STONE_DARK, renderMode);
                petImage(buffer, pet, cx + (cw - 22) / 2, cy + 1, hatched ? 0.0 : 0.65);
                buffer.drawText(cx + 2, cy + 10, clip(hatched
                    ? String.format("%s | ATK %d | HP+%d | MP+%d", pet.getRarity(), pet.getDamage(), pet.getHeal(), pet.getMana())
                    : "Tetaskan Telur Misteri di Toko Pet [P]", cw - 4),
                    hatched ? ColorPalette.HIGHLIGHT : ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            }
            return;
        }
        int row = y;
        for (Pet pet : Pet.values()) {
            if (row >= y + rows) break;
            boolean hatched = codex.getHatchedPets().contains(pet);
            String line = hatched
                ? String.format("[MENETAS] %-18s %-10s  ATK %2d  HP+%d  MP+%d",
                    pet.getTitle(), pet.getRarity(), pet.getDamage(), pet.getHeal(), pet.getMana())
                : String.format("[BELUM]   %-18s %-10s  (Tetaskan di Toko Pet)", "???", pet.getRarity());
            buffer.drawText(x, row++, clip(line, w),
                hatched ? ColorPalette.SUCCESS : ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        }
    }

    private void renderCodexBosses(ScreenBuffer buffer, int x, int y, int w, int rows) {
        if (renderMode != RenderMode.PLAIN_ASCII && w >= 130 && rows >= 27) {
            int i = 0;
            for (Codex.BossEntry boss : Codex.bossCatalog()) {
                int cx = x + (i % 3) * 44;
                int cy = y + (i / 3) * 14;
                int kills = codex.getBossDefeatCount(boss.id());
                buffer.drawStyledBox(cx, cy, 42, 13, kills > 0 ? "DIKALAHKAN " + kills + "x" : "TERKUNCI",
                    kills > 0 ? ColorPalette.HIGHLIGHT : ColorPalette.STONE_DARK, renderMode);
                PixelCanvas c = new PixelCanvas(22, 9);
                c.clear(0x1C1630);
                PixelArt.sprite(c, com.adaptiverpg.renderer.BossArt.sprite(i), 1, 1, 1, -1, 0.0);
                if (kills == 0) dim(c);
                c.flush(buffer, cx + 10, cy + 1);
                buffer.drawText(cx + 2, cy + 10, clip(boss.name(), 38), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
                buffer.drawText(cx + 2, cy + 11, clip(kills > 0 ? boss.note() : boss.biome() + " - kalahkan untuk buka", 38),
                    ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
                i++;
            }
            return;
        }
        int row = y;
        for (Codex.BossEntry boss : Codex.bossCatalog()) {
            if (row + 1 >= y + rows) break;
            int kills = codex.getBossDefeatCount(boss.id());
            boolean defeated = kills > 0;
            String header = defeated
                ? String.format("[DIKALAHKAN %dx] %s - %s (%s)", kills, boss.name(), boss.title(), boss.biome())
                : String.format("[TERKUNCI]      %s (%s)", boss.name(), boss.biome());
            buffer.drawText(x, row++, clip(header, w),
                defeated ? ColorPalette.HIGHLIGHT : ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            buffer.drawText(x + 4, row++, clip(defeated ? boss.note() : "Kalahkan bos ini untuk membuka catatan taktik.", w - 4),
                defeated ? ColorPalette.FG_DEFAULT : ColorPalette.STONE_DARK, ColorPalette.BG_DEFAULT);
            if (rows >= 20 && row < y + rows) {
                row++;
            }
        }
    }

    private void renderCodexAchievements(ScreenBuffer buffer, int x, int y, int w, int rows) {
        Achievement[] all = Achievement.values();
        if (renderMode != RenderMode.PLAIN_ASCII && w >= 120 && rows >= 30) {
            int cw = Math.min(28, (w - 8) / 5);
            for (Achievement ach : all) {
                int i = ach.ordinal();
                int cx = x + (i % 5) * (cw + 2);
                int cy = y + (i / 5) * 16;
                boolean unlocked = codex.getUnlockedAchievements().contains(ach);
                buffer.drawStyledBox(cx, cy, cw, 15, unlocked ? "TERBUKA" : "TERKUNCI",
                    unlocked ? ColorPalette.HIGHLIGHT : ColorPalette.STONE_DARK, renderMode);
                medal(buffer, cx + (cw - 20) / 2, cy + 1, i, unlocked);
                buffer.drawText(cx + Math.max(1, (cw - ach.getTitle().length()) / 2), cy + 10, clip(ach.getTitle(), cw - 2),
                    unlocked ? ColorPalette.HIGHLIGHT : ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
                int line = 0;
                StringBuilder text = new StringBuilder();
                for (String word : ach.getDescription().split(" ")) {
                    if (text.length() > 0 && text.length() + word.length() + 1 > cw - 4) {
                        if (line < 3) buffer.drawText(cx + 2, cy + 11 + line++, text.toString(), ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
                        text.setLength(0);
                    }
                    if (text.length() > 0) text.append(' ');
                    text.append(word);
                }
                if (line < 3) buffer.drawText(cx + 2, cy + 11 + line, clip(text.toString(), cw - 4), ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            }
            return;
        }
        int row = y;
        for (Achievement ach : all) {
            if (row >= y + rows) break;
            boolean unlocked = codex.getUnlockedAchievements().contains(ach);
            String line = String.format("%s %-20s - %s",
                unlocked ? "[TERBUKA] " : "[TERKUNCI]", ach.getTitle(), ach.getDescription());
            buffer.drawText(x, row++, clip(line, w),
                unlocked ? ColorPalette.HIGHLIGHT : ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            if (rows >= 22 && row < y + rows) {
                row++;
            }
        }
    }

    /** Rapor ringkas: sedikit tulisan, bar tanpa angka. Rinciannya ada di tombol [D]. */
    private void renderTelemetrySummary(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.fillRect(0, 0, w, h, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(0, 0, w, h, "RAPOR", ColorPalette.HIGHLIGHT, renderMode);

        int barW = Math.min(30, w - 20);
        int x = Math.max(2, (w - barW - 11) / 2);
        int y = Math.max(2, (h - 18) / 2);

        String level = "AYO BERTARUNG!";
        if (telemetry.getCompletedEncounterCount() > 0) {
            PlayerSkillModel model = bayesianEstimator.getCurrentModel();
            double beginner = model.probabilityOf(SkillLevel.BEGINNER);
            double middle = model.probabilityOf(SkillLevel.INTERMEDIATE);
            double advanced = model.probabilityOf(SkillLevel.ADVANCED);
            String star = renderMode == RenderMode.PLAIN_ASCII ? "*" : "\u2605";
            if (advanced >= middle && advanced >= beginner) {
                level = star.repeat(3) + "  MAHIR";
            } else if (middle >= beginner) {
                level = star.repeat(2) + "  MENENGAH";
            } else {
                level = star + "  PEMULA";
            }
        }
        drawCentered(buffer, y, level, ColorPalette.HIGHLIGHT);

        drawSummaryBar(buffer, x, y + 3, barW, "Tangkis", telemetry.getOverallParryAccuracy(), ColorPalette.SUCCESS);
        drawSummaryBar(buffer, x, y + 5, barW, "Slider", telemetry.getOverallSliderAccuracy(), ColorPalette.SUCCESS);

        java.util.Map<CombatActionType, Integer> counts = telemetry.getAggregatedActionCounts();
        int total = counts.values().stream().mapToInt(Integer::intValue).sum();
        CombatActionType[] order = {CombatActionType.ATTACK, CombatActionType.ABILITY, CombatActionType.DEFEND, CombatActionType.ITEM};
        String[] names = {"Serang", "Jurus", "Bertahan", "Ramuan"};
        int favorite = 0;
        for (int i = 0; i < order.length; i++) {
            int c = counts.getOrDefault(order[i], 0);
            if (c > counts.getOrDefault(order[favorite], 0)) {
                favorite = i;
            }
            drawSummaryBar(buffer, x, y + 8 + i, barW, names[i],
                total == 0 ? Double.NaN : (double) c / total, ColorPalette.BORDER);
        }

        // Peringatan hanya muncul bila satu aksi dipakai minimal separuh waktu.
        if (total >= 4 && counts.getOrDefault(order[favorite], 0) * 2 >= total) {
            String arrow = renderMode == RenderMode.PLAIN_ASCII ? ">> " : "\u279C ";
            drawCentered(buffer, y + 13, "! Musuh hafal " + names[favorite] + "-mu !", ColorPalette.DANGER);
            drawCentered(buffer, y + 14, arrow + (favorite == 0 ? "Pakai JURUS" : "Pakai SERANG"), ColorPalette.SUCCESS);
        }

        int by = Math.min(h - 2, y + 17);
        button(buffer, w / 2 - 18, by, 16, 1, "DETAIL [D]", ColorPalette.BORDER, InputAction.RIGHT);
        button(buffer, w / 2 + 2, by, 16, 1, "TUTUP [T]", ColorPalette.DANGER, InputAction.CANCEL);
    }

    private void drawCentered(ScreenBuffer buffer, int y, String text, TextColor color) {
        buffer.drawText(Math.max(1, (buffer.getWidth() - text.length()) / 2), y, text, color, ColorPalette.BG_DEFAULT);
    }

    private void drawSummaryBar(ScreenBuffer buffer, int x, int y, int barW, String label, double ratio, TextColor color) {
        buffer.drawText(x, y, label, ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        int percent = Double.isNaN(ratio) ? 0 : (int) Math.round(ratio * 100);
        if (Double.isNaN(ratio)) {
            buffer.drawText(x + 11, y, "-", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            return;
        }
        buffer.drawBar(x + 11, y, barW, percent, 100, color, renderMode);
    }

    /**
     * Dasbor Telemetri & Analitik Bayesian (in-game / pasca-lari) dalam Bahasa Indonesia.
     * Menampilkan kurva skill Bayesian, akurasi parry & slider, pola aksi favorit, serta alasan keputusan AI musuh.
     */
    private void renderTelemetryDashboard(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.fillRect(0, 0, w, h, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(0, 0, w, h, "DASBOR TELEMETRI & ANALITIK BAYESIAN", ColorPalette.HIGHLIGHT, renderMode);
        button(buffer, Math.max(2, w - 20), 1, 18, 1, "TUTUP [T/Esc]", ColorPalette.DANGER, InputAction.CANCEL);
        button(buffer, Math.max(2, w - 39), 1, 17, 1, "RINGKAS [D]", ColorPalette.HIGHLIGHT, InputAction.RIGHT);

        PlayerSkillModel model = bayesianEstimator.getCurrentModel();
        DifficultyProfile profile = difficultyController.getCurrentProfile();
        String tierName = profile.getTier().getDisplayName();

        buffer.drawText(3, 1, clip(String.format(
            "Tingkat: %s (%.2fx) | Keyakinan: %d%% | Pertarungan: %d (Menang: %d) | Direktur: %s",
            tierName, profile.scalarLevel(),
            Math.round(model.getConfidence() * 100),
            telemetry.getCompletedEncounterCount(),
            telemetry.getVictoryCount(),
            directorPlan.mode().getDisplayName()), Math.max(20, w - 44)),
            ColorPalette.BORDER, ColorPalette.BG_DEFAULT);

        boolean wide = w >= 108 && h >= 30;
        int leftW = wide ? (w - 6) / 2 : w - 4;
        int rightX = wide ? leftW + 4 : 2;
        int rightW = wide ? (w - rightX - 2) : w - 4;
        int topH = wide ? Math.max(15, (h - 6) / 2 + 2) : 11;

        // Panel Kiri Atas: Kurva Skill Bayesian & Distribusi Posterior
        buffer.drawStyledBox(2, 3, leftW, topH, "KURVA SKILL BAYESIAN & POSTERIOR", ColorPalette.BORDER, renderMode);
        int barW = Math.max(10, Math.min(26, leftW - 24));
        buffer.drawText(4, 4, String.format("Pemula   %3d%%", Math.round(model.probabilityOf(SkillLevel.BEGINNER) * 100)),
            ColorPalette.SUCCESS, ColorPalette.BG_DEFAULT);
        buffer.drawBar(18, 4, barW, (int) Math.round(model.probabilityOf(SkillLevel.BEGINNER) * 100), 100, ColorPalette.SUCCESS, renderMode);

        buffer.drawText(4, 5, String.format("Menengah %3d%%", Math.round(model.probabilityOf(SkillLevel.INTERMEDIATE) * 100)),
            ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        buffer.drawBar(18, 5, barW, (int) Math.round(model.probabilityOf(SkillLevel.INTERMEDIATE) * 100), 100, ColorPalette.HIGHLIGHT, renderMode);

        buffer.drawText(4, 6, String.format("Mahir    %3d%%", Math.round(model.probabilityOf(SkillLevel.ADVANCED) * 100)),
            ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
        buffer.drawBar(18, 6, barW, (int) Math.round(model.probabilityOf(SkillLevel.ADVANCED) * 100), 100, ColorPalette.DANGER, renderMode);

        List<PlayerTelemetry.SkillHistoryPoint> curve = telemetry.getSkillCurve();
        int chartTop = 8;
        int chartH = Math.max(3, topH - 7);
        if (curve.isEmpty()) {
            buffer.drawText(4, chartTop + 1, "Belum ada data kurva. Selesaikan pertarungan untuk melihat grafik!",
                ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        } else {
            int maxPoints = Math.min(curve.size(), Math.max(1, (leftW - 10) / 3));
            int startIdx = Math.max(0, curve.size() - maxPoints);
            buffer.drawText(4, chartTop, "Kurva Skor Skill (0-100%) per Pertarungan:", ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            int plotTop = chartTop + 1;
            int plotRows = Math.max(2, chartH - 2);
            for (int r = 0; r < plotRows; r++) {
                int pctLabel = 100 - (r * 100 / Math.max(1, plotRows - 1));
                buffer.drawText(4, plotTop + r, String.format("%3d|", pctLabel), ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            }
            for (int i = 0; i < maxPoints; i++) {
                PlayerTelemetry.SkillHistoryPoint pt = curve.get(startIdx + i);
                int colX = 9 + i * 3;
                int filledRows = Math.max(1, (int) Math.round(pt.expectedSkill() * plotRows));
                TextColor colColor = pt.victory() ? tierColor(pt.tier()) : ColorPalette.DANGER;
                char block = renderMode == RenderMode.PLAIN_ASCII ? '#' : '\u2588';
                for (int r = 0; r < filledRows && r < plotRows; r++) {
                    int rowY = plotTop + plotRows - 1 - r;
                    buffer.setCell(colX, rowY, block, colColor, ColorPalette.BG_DEFAULT);
                    buffer.setCell(colX + 1, rowY, block, colColor, ColorPalette.BG_DEFAULT);
                }
                if (plotTop + plotRows < 3 + topH - 1) {
                    buffer.drawText(colX, plotTop + plotRows, String.format("%2d", pt.encounterIndex() % 100),
                        ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
                }
            }
        }

        // Panel Kanan Atas: Akurasi Parry, Slider & Pola Serangan Favorit
        if (wide) {
            buffer.drawStyledBox(rightX, 3, rightW, topH, "AKURASI PARRY & POLA SERANGAN FAVORIT", ColorPalette.SUCCESS, renderMode);
            double parryAcc = telemetry.getOverallParryAccuracy();
            String parryText = Double.isNaN(parryAcc)
                ? "Belum ada percobaan parry"
                : String.format("%d/%d (%d%%)", telemetry.getTotalParrySuccesses(), telemetry.getTotalParryAttempts(), Math.round(parryAcc * 100));
            buffer.drawText(rightX + 2, 5, "Akurasi Parry  : " + parryText, ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            if (!Double.isNaN(parryAcc)) {
                buffer.drawBar(rightX + 2, 6, Math.max(12, rightW - 6), (int) Math.round(parryAcc * 100), 100, ColorPalette.HIGHLIGHT, renderMode);
            }

            double sliderAcc = telemetry.getOverallSliderAccuracy();
            String sliderText = Double.isNaN(sliderAcc)
                ? "Belum ada data slider"
                : String.format("%d/%d (%d%%)", telemetry.getTotalSliderHits(), telemetry.getTotalSliderAttempts(), Math.round(sliderAcc * 100));
            buffer.drawText(rightX + 2, 8, "Akurasi Slider : " + sliderText, ColorPalette.BORDER, ColorPalette.BG_DEFAULT);
            if (!Double.isNaN(sliderAcc)) {
                buffer.drawBar(rightX + 2, 9, Math.max(12, rightW - 6), (int) Math.round(sliderAcc * 100), 100, ColorPalette.BORDER, renderMode);
            }

            buffer.drawText(rightX + 2, 11, "Pola Aksi Favorit:", ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            java.util.Map<CombatActionType, Integer> counts = telemetry.getAggregatedActionCounts();
            int totalActions = counts.values().stream().mapToInt(Integer::intValue).sum();
            CombatActionType[] order = {CombatActionType.ATTACK, CombatActionType.ABILITY, CombatActionType.DEFEND, CombatActionType.ITEM};
            String[] names = {"Serang  ", "Jurus   ", "Bertahan", "Ramuan  "};
            TextColor[] cols = {ColorPalette.DANGER, ColorPalette.HIGHLIGHT, ColorPalette.BORDER, ColorPalette.SUCCESS};
            int actBarW = Math.max(8, rightW - 28);
            for (int i = 0; i < order.length && 12 + i < 3 + topH - 1; i++) {
                int c = counts.getOrDefault(order[i], 0);
                int pct = totalActions == 0 ? 0 : (int) Math.round(c * 100.0 / totalActions);
                buffer.drawText(rightX + 2, 12 + i, String.format("%s %3d (%2d%%)", names[i], c, pct), cols[i], ColorPalette.BG_DEFAULT);
                buffer.drawBar(rightX + 22, 12 + i, actBarW, pct, 100, cols[i], renderMode);
            }
        }

        // Panel Bawah: Alasan Keputusan AI Musuh (Why the AI chose its counters)
        int bottomY = 3 + topH + 1;
        int bottomH = Math.max(5, h - bottomY - 1);
        buffer.drawStyledBox(2, bottomY, w - 4, bottomH, "ALASAN KEPUTUSAN & COUNTER AI MUSUH", ColorPalette.ARCANE, renderMode);
        List<PlayerTelemetry.AiDecisionRecord> decisions = telemetry.getAiDecisions();
        if (decisions.isEmpty()) {
            buffer.drawText(4, bottomY + 2, "Belum ada keputusan AI tercatat. Bertarunglah untuk melihat analisis counter AI!",
                ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        } else {
            int maxRows = Math.max(1, bottomH - 2);
            int start = Math.max(0, decisions.size() - maxRows);
            int row = bottomY + 1;
            for (int i = start; i < decisions.size() && row < bottomY + bottomH - 1; i++) {
                PlayerTelemetry.AiDecisionRecord rec = decisions.get(i);
                String line = String.format("> [%s] %s", rec.enemyName(), rec.reason());
                buffer.drawText(4, row++, clip(line, w - 8),
                    rec.reason().contains("Fase 2") ? ColorPalette.ARCANE : ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            }
        }
    }

    private void recordCurrentRunToLeaderboard(String outcome) {
        long durationSec = Math.max(0L, (System.currentTimeMillis() - runStartedAt) / 1000L);
        int stageReached = Math.max(worldMap.getCurrentStage() + 1, codex.getMaxStageReached() + 1);
        int rank = leaderboard.recordRun(
            player.getName(),
            stageReached,
            player.getLevel(),
            player.getGold(),
            runKills,
            runBossesDefeated,
            difficultyController.getCurrentProfile().getTier(),
            outcome,
            durationSec
        );
        try {
            leaderboard.save();
        } catch (IOException ignored) {
            // Do not crash gameplay if leaderboard storage is unavailable
        }
        if (rank == 1) {
            pushLog("REKOR PRIBADI BARU (#1)! Skor: " + leaderboard.getBestRecord().map(Leaderboard.RunRecord::score).orElse(0));
        }
    }

    /**
     * Layar Papan Rekor Pribadi (Personal Best Leaderboard).
     */
    private void renderLeaderboard(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.fillRect(0, 0, w, h, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(0, 0, w, h,
            "PAPAN REKOR PRIBADI  |  Total Percobaan: " + leaderboard.getTotalRunsRecorded(),
            ColorPalette.ARCANE, renderMode);
        button(buffer, Math.max(2, w - 20), 1, 18, 1, "TUTUP [R/Esc]", ColorPalette.DANGER, InputAction.CANCEL);

        // Ringkasan Rekor Terbaik
        int sumY = 3;
        int sumH = 5;
        buffer.drawStyledBox(2, sumY, w - 4, sumH, "REKOR TERBAIK ANDA", ColorPalette.HIGHLIGHT, renderMode);
        Optional<Leaderboard.RunRecord> best = leaderboard.getBestRecord();
        if (best.isPresent()) {
            Leaderboard.RunRecord top = best.get();
            String line1 = String.format(
                "Skor Terbaik: %d   |   Stage Tertinggi: %d   |   Level Tertinggi: %d   |   Kill Terbanyak: %d",
                top.score(), leaderboard.getHighestStage(), leaderboard.getHighestLevel(), leaderboard.getMostKills()
            );
            String line2 = String.format(
                "Run #1 (%s): %s pada Tier %s  |  Bos: %d  |  Gold: %d  |  Durasi: %s  |  %s",
                top.playerName(), top.outcome(), top.difficultyTier(), top.bossesDefeated(), top.gold(),
                Leaderboard.formatDuration(top.durationSeconds()), top.recordedAt()
            );
            buffer.drawText(4, sumY + 1, clip(line1, w - 8), ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            buffer.drawText(4, sumY + 2, clip(line2, w - 8), ColorPalette.SUCCESS, ColorPalette.BG_DEFAULT);
        } else {
            buffer.drawText(4, sumY + 1,
                "Belum ada rekor tercatat. Kalahkan Bos atau selesaikan percobaan untuk mencatat rekor pribadi Anda!",
                ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        }

        // Tabel Top 10 Rekor
        int tableY = sumY + sumH + 1;
        int tableH = Math.max(8, h - tableY - 2);
        buffer.drawStyledBox(2, tableY, w - 4, tableH, "TOP 10 REKOR PRIBADI", ColorPalette.BORDER, renderMode);

        String header = String.format("%-4s %-14s %-8s %-6s %-4s %-5s %-4s %-10s %-10s %-6s %s",
            "#", "NAMA", "SKOR", "STAGE", "LV", "KILL", "BOS", "TIER", "HASIL", "DURASI", "TANGGAL");
        buffer.drawText(4, tableY + 1, clip(header, w - 8), ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        buffer.drawText(4, tableY + 2, "-".repeat(Math.max(10, Math.min(w - 8, 108))), ColorPalette.STONE_DARK, ColorPalette.BG_DEFAULT);

        List<Leaderboard.RunRecord> entries = leaderboard.getTopRecords();
        if (entries.isEmpty()) {
            buffer.drawText(4, tableY + 4, "(Belum ada data papan rekor)", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        } else {
            int maxRows = Math.max(1, tableH - 4);
            for (int i = 0; i < Math.min(entries.size(), maxRows); i++) {
                Leaderboard.RunRecord r = entries.get(i);
                String rowText = String.format("%-4s %-14s %-8d %-6d %-4d %-5d %-4d %-10s %-10s %-6s %s",
                    "#" + (i + 1), clip(r.playerName(), 14), r.score(), r.stageReached(), r.playerLevel(),
                    r.kills(), r.bossesDefeated(), r.difficultyTier(), r.outcome(),
                    Leaderboard.formatDuration(r.durationSeconds()), r.recordedAt());
                TextColor rowColor = i == 0
                    ? ColorPalette.HIGHLIGHT
                    : ("VICTORY".equalsIgnoreCase(r.outcome()) ? ColorPalette.SUCCESS : ColorPalette.FG_DEFAULT);
                buffer.drawText(4, tableY + 3 + i, clip(rowText, w - 8), rowColor, ColorPalette.BG_DEFAULT);
            }
        }

        buffer.drawText(3, h - 2,
            clip("Skor dihitung dari Stage, Level, Kill, Bos, Gold, Bonus Kemenangan, dan pengali Tier Bayesian. Tekan [R] atau [Esc] untuk tutup.", w - 6),
            ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
    }

    public void handleNameEntryKey(KeyStroke key) {
        if (!nameEntryOpen || key == null) {
            return;
        }
        KeyType type = key.getKeyType();
        if (type == KeyType.Enter) {
            confirmNameAndStartNewGame();
            return;
        }
        if (type == KeyType.Escape) {
            nameEntryOpen = false;
            soundManager.playMenuSelect();
            dirty = true;
            return;
        }
        if (type == KeyType.Backspace) {
            if (nameDraft.length() > 0) {
                nameDraft.deleteCharAt(nameDraft.length() - 1);
                dirty = true;
            }
            return;
        }
        if (type == KeyType.Character && key.getCharacter() != null) {
            char ch = key.getCharacter();
            if (nameDraft.length() < 14 && (Character.isLetterOrDigit(ch) || ch == ' ' || ch == '_' || ch == '-')) {
                nameDraft.append(ch);
                dirty = true;
            }
        }
    }

    private void confirmNameAndStartNewGame() {
        String chosen = Leaderboard.sanitizePlayerName(nameDraft.toString());
        nameEntryOpen = false;
        soundManager.playMenuSelect();
        startNewGameWithName(chosen);
    }

    private void startNewGameWithName(String playerName) {
        this.player = new Player(Leaderboard.sanitizePlayerName(playerName));
        this.worldMap = new WorldMap();
        this.labyrinthConquered = false;
        this.runStartedAt = System.currentTimeMillis();
        this.runKills = 0;
        this.runBossesDefeated = 0;
        resetEncounters();
        player.setPowerBuff(0);
        this.statusBanner = "Halo " + player.getName() + "! Jelajahi dungeon dengan WASD. Kalahkan bos [B] untuk membuka portal [>].";
        transitionTo(GameState.EXPLORATION);
    }

    private void renderNameEntry(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        int bw = Math.min(62, Math.max(44, w - 12));
        int bh = 13;
        int x = Math.max(1, (w - bw) / 2);
        int y = Math.max(2, (h - bh) / 2);
        buffer.fillRect(x, y, bw, bh, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(x, y, bw, bh, "MASUKKAN NAMA PETUALANG", ColorPalette.HIGHLIGHT, renderMode);

        buffer.drawText(x + 3, y + 2, "Nama ini akan dicatat di Papan Rekor agar bisa dibandingkan dengan teman:",
            ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        boolean blink = (System.currentTimeMillis() / 450) % 2 == 0;
        String display = nameDraft.isEmpty() ? "(kosong = Hero)" : nameDraft.toString();
        String cursor = blink ? "_" : " ";
        int fieldW = bw - 6;
        buffer.fillRect(x + 3, y + 4, fieldW, 3, ' ', ColorPalette.HIGHLIGHT, ColorPalette.STONE_DARK);
        buffer.drawText(x + 5, y + 5, clip(display + (nameDraft.isEmpty() ? "" : cursor), fieldW - 4),
            nameDraft.isEmpty() ? ColorPalette.MUTED : ColorPalette.HIGHLIGHT, ColorPalette.STONE_DARK);

        buffer.drawText(x + 3, y + 8, "Ketik huruf/angka (maks 14), Backspace hapus, Enter mulai.",
            ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        int btnW = Math.min(24, (bw - 10) / 2);
        button(buffer, x + 3, y + 9, btnW, 3, "MULAI [Enter]", ColorPalette.SUCCESS, InputAction.CONFIRM);
        button(buffer, x + bw - btnW - 3, y + 9, btnW, 3, "BATAL [Esc]", ColorPalette.DANGER, InputAction.CANCEL);
    }

    private void updateCombatSpeechBubbles(CombatAction action, CombatResult result) {
        if (activeEnemy == null || result == null) {
            return;
        }
        CombatDialogue.PlayerContext playerCtx;
        CombatDialogue.EnemyMood enemyMood;

        if (activeEnemy.isBoss() && activeEnemy.isPhaseTwo() && result.getLogEntries().stream().anyMatch(l -> l.contains("FASE 2"))) {
            playerCtx = CombatDialogue.PlayerContext.BOSS_PHASE_TWO;
            enemyMood = CombatDialogue.EnemyMood.PHASE_TWO;
        } else if (action.getType() == CombatActionType.ITEM) {
            playerCtx = CombatDialogue.PlayerContext.HEAL;
            enemyMood = CombatDialogue.EnemyMood.MOCKING;
        } else if (action.getType() == CombatActionType.DEFEND) {
            playerCtx = CombatDialogue.PlayerContext.DEFEND;
            enemyMood = CombatDialogue.EnemyMood.BOASTING;
        } else if (result.isDefenseSucceeded() && result.getDamageReceivedByPlayer() < 15) {
            playerCtx = CombatDialogue.PlayerContext.PARRY_SUCCESS;
            enemyMood = CombatDialogue.EnemyMood.PARRIED;
        } else if (result.isPlayerCriticalHit()) {
            playerCtx = CombatDialogue.PlayerContext.CRITICAL;
            enemyMood = CombatDialogue.EnemyMood.ANGRY;
        } else if (result.getDamageReceivedByPlayer() > 0 && result.getDamageDealtByPlayer() == 0) {
            playerCtx = CombatDialogue.PlayerContext.HURT;
            enemyMood = CombatDialogue.EnemyMood.MOCKING;
        } else if (result.getDamageDealtByPlayer() > 0) {
            playerCtx = CombatDialogue.PlayerContext.ATTACK_HIT;
            enemyMood = random.nextBoolean() ? CombatDialogue.EnemyMood.HURT : CombatDialogue.EnemyMood.ANGRY;
        } else {
            playerCtx = CombatDialogue.PlayerContext.OPENING;
            enemyMood = CombatDialogue.EnemyMood.THREATENING;
        }

        combatVisual.setSpeechBubbles(
            CombatDialogue.generatePlayerLine(playerCtx, random),
            CombatDialogue.generateEnemyLine(activeEnemy, enemyMood, random)
        );
    }

    private void renderCombatSpeechBubbles(ScreenBuffer buffer, int w, int topY) {
        int maxBubbleW = Math.min(54, (w - 10) / 2);
        if (maxBubbleW < 22) {
            return;
        }
        String heroLine = combatVisual.getHeroSpeech();
        if (heroLine != null && !heroLine.isBlank()) {
            drawSpeechBubble(buffer, 3, topY, maxBubbleW, player.getName(), heroLine, ColorPalette.HP_HIGH, true);
        }
        String enemyLine = combatVisual.getEnemySpeech();
        if (enemyLine != null && !enemyLine.isBlank() && activeEnemy != null) {
            int ex = Math.max(4 + maxBubbleW, w - maxBubbleW - 3);
            TextColor border = activeEnemy.isBoss() ? ColorPalette.DANGER : ColorPalette.HIGHLIGHT;
            drawSpeechBubble(buffer, ex, topY, maxBubbleW, activeEnemy.getName(), enemyLine, border, false);
        }
    }

    private void drawSpeechBubble(
        ScreenBuffer buffer,
        int x,
        int y,
        int maxW,
        String speaker,
        String message,
        TextColor borderColor,
        boolean tailLeft
    ) {
        int innerW = Math.max(12, maxW - 4);
        List<String> lines = wrapTwoLines(message, innerW);
        int boxW = Math.min(maxW, Math.max(speaker.length() + 6,
            lines.stream().mapToInt(String::length).max().orElse(12) + 4));
        int boxH = lines.size() + 2;
        buffer.fillRect(x, y, boxW, boxH, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(x, y, boxW, boxH, clip(speaker, boxW - 4), borderColor, renderMode);
        for (int i = 0; i < lines.size(); i++) {
            buffer.drawText(x + 2, y + 1 + i, clip(lines.get(i), boxW - 4), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        }
        int tailX = tailLeft ? x + 4 : Math.max(x + 2, x + boxW - 6);
        buffer.drawText(tailX, y + boxH, "\\/", borderColor, ColorPalette.BG_DEFAULT);
    }

    private static List<String> wrapTwoLines(String text, int maxLen) {
        if (text.length() <= maxLen) {
            return List.of(text);
        }
        int split = text.lastIndexOf(' ', maxLen);
        if (split <= 0) {
            split = maxLen;
        }
        String first = text.substring(0, split).trim();
        String rest = text.substring(split).trim();
        if (rest.length() > maxLen) {
            rest = rest.substring(0, Math.max(1, maxLen - 3)) + "...";
        }
        return List.of(first, rest);
    }

    /**
     * Pokemon-style battle opening transition: double flash + alternating horizontal wipe for normal monsters,
     * and dramatic crimson/gold warning strobe + iris shutter + boss reveal banner for bosses.
     */
    private void renderBattleIntroOverlay(ScreenBuffer buffer, int w, int h) {
        double p = combatVisual.battleIntroProgress;
        boolean boss = combatVisual.battleIntroBoss;

        if (boss) {
            // Phase 1 (0.00 - 0.25): Dramatic crimson/gold warning strobe
            if (p < 0.25) {
                boolean flash = ((int) (p * 28)) % 2 == 0;
                TextColor bg = flash ? ColorPalette.DANGER : ColorPalette.BG_DEFAULT;
                TextColor fg = flash ? ColorPalette.HIGHLIGHT : ColorPalette.DANGER;
                buffer.fillRect(0, 0, w, h, flash ? '!' : ' ', fg, bg);
                buffer.drawTextCentered(h / 2 - 1, "==================================================", ColorPalette.HIGHLIGHT, bg);
                buffer.drawTextCentered(h / 2, "   !!! PERINGATAN: BOS MITOLOGI MUNCUL !!!   ", ColorPalette.HIGHLIGHT, bg);
                buffer.drawTextCentered(h / 2 + 1, "==================================================", ColorPalette.HIGHLIGHT, bg);
                return;
            }
            // Phase 2 (0.25 - 0.72): Cinematic iris/curtain shutter + Boss Title Banner
            if (p < 0.72) {
                double t = (p - 0.25) / 0.47;
                int bandH = (int) Math.round((h / 2.0) * (1.0 - Math.abs(t - 0.5) * 1.4));
                bandH = Math.max(3, Math.min(h / 2, bandH));
                buffer.fillRect(0, 0, w, bandH, ' ', ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
                buffer.fillRect(0, h - bandH, w, bandH, ' ', ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
                buffer.fillRect(0, bandH, w, 1, '=', ColorPalette.HIGHLIGHT, ColorPalette.DANGER);
                buffer.fillRect(0, Math.max(0, h - bandH - 1), w, 1, '=', ColorPalette.HIGHLIGHT, ColorPalette.DANGER);

                int boxW = Math.min(72, w - 8);
                int bx = (w - boxW) / 2;
                int by = h / 2 - 3;
                buffer.fillRect(bx, by, boxW, 6, ' ', ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
                buffer.drawStyledBox(bx, by, boxW, 6, "BOSS ENCOUNTER", ColorPalette.DANGER, renderMode);
                buffer.drawTextCentered(by + 2, ">>> " + combatVisual.battleIntroTitle.toUpperCase() + " <<<",
                    ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
                buffer.drawTextCentered(by + 3, "Siapkan Parry dan baca polanya!",
                    ColorPalette.ARCANE, ColorPalette.BG_DEFAULT);
                return;
            }
            // Phase 3 (0.72 - 1.00): Curtain opens cleanly revealing the arena
            double open = (p - 0.72) / 0.28;
            int curtain = (int) Math.round((h / 2.0) * (1.0 - open));
            if (curtain > 0) {
                buffer.fillRect(0, 0, w, curtain, ' ', ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
                buffer.fillRect(0, h - curtain, w, curtain, ' ', ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
            }
            return;
        }

        // Standard Pokemon-style wild monster intro
        if (p < 0.22) {
            boolean flash = ((int) (p * 24)) % 2 == 0;
            if (flash) {
                buffer.fillRect(0, 0, w, h, ' ', ColorPalette.BG_DEFAULT, ColorPalette.HIGHLIGHT);
            }
            return;
        }
        // Alternating horizontal venetian-blind bars sweeping closed then open
        double sweep = p < 0.62 ? (p - 0.22) / 0.40 : 1.0 - ((p - 0.62) / 0.38);
        int barLen = (int) Math.round(w * Math.max(0.0, Math.min(1.0, sweep)));
        for (int row = 0; row < h; row++) {
            boolean leftToRight = (row % 2) == 0;
            int startX = leftToRight ? 0 : Math.max(0, w - barLen);
            TextColor bandBg = (row % 4 < 2) ? ColorPalette.BG_DEFAULT : ColorPalette.STONE_DARK;
            if (barLen > 0) {
                buffer.fillRect(startX, row, barLen, 1, ' ', ColorPalette.HIGHLIGHT, bandBg);
            }
        }
        if (p >= 0.35 && p <= 0.80) {
            int boxW = Math.min(54, w - 8);
            int bx = (w - boxW) / 2;
            int by = h / 2 - 2;
            buffer.fillRect(bx, by, boxW, 5, ' ', ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            buffer.drawStyledBox(bx, by, boxW, 5, "PERTARUNGAN DIMULAI!", ColorPalette.HIGHLIGHT, renderMode);
            buffer.drawTextCentered(by + 2, combatVisual.battleIntroTitle + " menghadang!",
                ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        }
    }

    private void renderMainMenu(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        buffer.drawStyledBox(0, 0, w, h, "ADAPTIVE TERMINAL RPG - MYTHIC LABYRINTH (JAVA 21)", ColorPalette.BORDER, renderMode);

        int grassTop = Math.max(14, h - 12);
        boolean pixel = renderMode != RenderMode.PLAIN_ASCII && w >= 100 && h >= 32;
        if (pixel) {
            renderTitleScene(buffer, w, h);
        } else {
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
        int boxH = 12;
        buffer.fillRect(menuX, menuY, menuW, boxH, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(menuX, menuY, menuW, boxH, (ascii ? "MAIN MENU" : "\uF11B  MAIN MENU"), ColorPalette.HIGHLIGHT, renderMode);
        buffer.drawText(menuX + 3, menuY + 2, "[1] " + (ascii ? "" : "\uF521 ") + "New Adventure", ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX + 3, menuY + 3, "[2] " + (ascii ? "" : "\uF290 ") + "Load Saved Game" + (saveManager.saveExists() ? " (Available)" : " (None)"),
            ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX + 3, menuY + 4, "[R] Personal Best Leaderboard"
            + leaderboard.getBestRecord().map(r -> " (Best: " + r.score() + ")").orElse(""),
            ColorPalette.ARCANE, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX + 3, menuY + 5, "[M] Render Mode : " + renderMode.getDisplayName(),
            ColorPalette.BORDER, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX + 3, menuY + 6, "[F] Difficulty  : " + difficultyController.getMode(),
            tierColor(tier), ColorPalette.BG_DEFAULT);
        buffer.drawPill(menuX + menuW - tier.getDisplayName().length() - 6, menuY + 6,
            " " + tier.getDisplayName().toUpperCase() + " ", ColorPalette.BG_DEFAULT, tierColor(tier), renderMode);
        buffer.drawText(menuX + 3, menuY + 7, "[N] " + (ascii ? "" : (soundManager.isEnabled() ? "\uF028 " : "\uF026 "))
            + "Sound SFX   : " + (soundManager.isEnabled() ? "ON" : "OFF"),
            ColorPalette.SUCCESS, ColorPalette.BG_DEFAULT);
        buffer.drawText(menuX + 3, menuY + 9, "[Q] Quit", ColorPalette.DANGER, ColorPalette.BG_DEFAULT);

        buffer.drawText(2, h - 2, statusBanner, ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void renderGameMenu(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        renderTitleScene(buffer, w, h);
        buffer.fillRect(0, 0, w, 2, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.fillRect(0, h - 2, w, 2, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        drawLogo(buffer, "MYTHIC", w, 2);
        drawLogo(buffer, "LABYRINTH", w, 9);

        int bw = 36;
        int x = (w - bw) / 2;
        button(buffer, x, 17, bw, 3, "MAIN BARU [1]", ColorPalette.HIGHLIGHT, InputAction.OPTION_1);
        button(buffer, x, 21, bw, 3, saveManager.saveExists() ? "LANJUTKAN [2]" : "LANJUTKAN [2] (kosong)",
            saveManager.saveExists() ? ColorPalette.SUCCESS : ColorPalette.STONE_DARK, InputAction.OPTION_2);
        String bestLabel = leaderboard.getBestRecord()
            .map(r -> "PAPAN REKOR [R] (" + r.score() + ")")
            .orElse("PAPAN REKOR [R]");
        button(buffer, x, 25, bw, 3, bestLabel, ColorPalette.ARCANE, InputAction.OPEN_LEADERBOARD);
        button(buffer, x, 29, 17, 3, "SUARA:" + (soundManager.isEnabled() ? "ON" : "OFF") + " [N]",
            ColorPalette.BORDER, InputAction.TOGGLE_SOUND);
        button(buffer, x + 19, 29, 17, 3, "SULIT [F]",
            ColorPalette.FG_DEFAULT, InputAction.TOGGLE_DIFFICULTY_MODE);
        button(buffer, x, 33, bw, 3, "KELUAR [Q]", ColorPalette.DANGER, InputAction.QUIT);
        buffer.drawText(2, h - 1, clip(statusBanner, w - 30), ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        buffer.drawText(w - 22, h - 1, "[M] Ganti tampilan", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
    }

    /** Judul pixel 5x5, tiap titik selebar dua sel. */
    private void drawLogo(ScreenBuffer buffer, String word, int w, int row) {
        String letters = "MYTHICLABRN";
        String[] glyphs = {
            "#...###.###.#.##...##...#",
            "#...#.#.#...#....#....#..",
            "#####..#....#....#....#..",
            "#...##...#######...##...#",
            "#####..#....#....#..#####",
            ".#####....#....#.....####",
            "#....#....#....#....#####",
            ".###.#...#######...##...#",
            "####.#...#####.#...#####.",
            "####.#...#####.#..#.#...#",
            "#...###..##.#.##..###...#"
        };
        int width = word.length() * 12 - 2;
        PixelCanvas c = new PixelCanvas(width, 6);
        int startX = (w - width) / 2;
        for (int i = 0; i < word.length(); i++) {
            String g = glyphs[letters.indexOf(word.charAt(i))];
            for (int p = 0; p < 25; p++) {
                if (g.charAt(p) == '#') {
                    c.rect(i * 12 + (p % 5) * 2, (p / 5) * 2, 2, 2, p < 10 ? 0xFFE060 : p < 20 ? 0xF0A020 : 0xC06010);
                }
            }
        }
        for (int y = 0; y < c.height(); y += 2) {
            for (int x = 0; x < c.width(); x++) {
                int top = c.get(x, y);
                int bottom = c.get(x, y + 1);
                if (top != 0 || bottom != 0) {
                    buffer.setCell(startX + x, row + y / 2, '\u2580',
                        PixelCanvas.color(top == 0 ? 0x100C1C : top), PixelCanvas.color(bottom == 0 ? 0x100C1C : bottom));
                } else {
                    buffer.setCell(startX + x, row + y / 2, ' ', PixelCanvas.color(0x100C1C), PixelCanvas.color(0x100C1C));
                }
            }
        }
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

        if (renderMode != RenderMode.PLAIN_ASCII && w >= 100 && h >= 32) {
            renderDungeon(buffer, w, h);
            return;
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
            buffer.drawText(panelX + 2, 24, lGrass + "  Semak               " + lCamp + "  Monster", ColorPalette.GRASS_BRIGHT, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, 25, lChest + "  Treasure Chest        >  Stage Portal", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, 26, "B  Bos Stage (Medusa / Hydra)", ColorPalette.DANGER, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, 27, "X  BOS TERAKHIR: MINOTAUR (Stage 3)", ColorPalette.ARCANE, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, 29, "Tiers: Noob -> Amateur -> Skilled -> Pro -> Adv -> Extreme -> Demonic -> Apollyon", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        } else {
            renderAnalyticsPanel(buffer, Math.min(48, Math.max(26, w - 30)), 4);
        }

        buffer.drawText(3, h - 3, "[WASD] Gerak  [P] Toko  [I] Tas  [C] Kodeks  [T] Analitik  [V] Simpan  [M] Mode  [F] Sulit  [N] Suara  [Q] Keluar",
            ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        buffer.drawText(3, h - 2, statusBanner, ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void renderChoiceBox(ScreenBuffer buffer) {
        boolean wide = buffer.getWidth() >= 100;
        int bw = wide ? buffer.getWidth() - 40 : buffer.getWidth() - 2;
        int y = buffer.getHeight() - 6;
        boolean boss = worldMap.getBossIdAt(pendingMonster[0], pendingMonster[1]).isPresent();
        buffer.fillRect(1, y, bw, 5, ' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        buffer.drawStyledBox(1, y, bw, 5,
            boss ? "BOS STAGE DI DEKATMU! (WASD tetap bebas jalan)" : "MONSTER DI DEKATMU! (WASD tetap bebas jalan)",
            ColorPalette.DANGER, renderMode);
        int each = Math.min(28, (bw - 6) / 2);
        int x = 1 + (bw - (each * 2 + 4)) / 2;
        button(buffer, x, y + 1, each, 3, "LAWAN [1]", ColorPalette.DANGER, InputAction.OPTION_1);
        button(buffer, x + each + 4, y + 1, each, 3, "KABUR [2]", ColorPalette.SUCCESS, InputAction.OPTION_2);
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
        int stage = worldMap.getCurrentStage();
        boolean labyrinth = false;
        DungeonArt.Theme look = DungeonArt.theme(stage);
        TextColor baseGrassBg = PixelCanvas.color(look.floor());
        TextColor bladeColor = PixelCanvas.color(look.accent());
        TextColor wallBg = PixelCanvas.color(look.mortar());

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
                            TextColor fg = speck ? bladeColor : baseGrassBg;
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
        String phaseTag = activeEnemy.isPhaseTwo() && activeEnemy.getPhaseStance() != null
            ? " | FASE 2: " + activeEnemy.getPhaseStance().getDisplayName()
            : "";
        String title = activeEnemy.isBoss()
            ? String.format("PERTARUNGAN BOS: %s%s | Giliran %d | %s %.2fx | SFX: %s",
                activeEnemy.getName().toUpperCase(), phaseTag,
                combatEngine.getTurnNumber(), tierLabel, profile.scalarLevel(), soundManager.isEnabled() ? "NYALA" : "MATI")
            : String.format("PERTARUNGAN - Giliran %d | Tingkat: %s (%.2fx %s) | SFX: %s",
                combatEngine.getTurnNumber(), tierLabel, profile.scalarLevel(), difficultyController.getMode(),
                soundManager.isEnabled() ? "NYALA" : "MATI");
        buffer.drawStyledBox(0, 0, w, h, title, activeEnemy.isBoss() ? ColorPalette.DANGER : ColorPalette.BORDER, renderMode);

        Sprite heroSprite = gearedHero();
        Sprite enemySprite = spriteLoader.getOrLoadBuiltIn(activeEnemy.getSpriteId());

        boolean compact = w < 106 || h < 32;
        int grassTop = compact ? 9 : 17;
        int grassBottom = compact ? 11 : 22;
        boolean pixel = !compact && renderMode != RenderMode.PLAIN_ASCII;
        if (!pixel) {
            renderBattleLandscape(buffer, 1, 2, w - 2, grassTop, grassBottom, worldMap.getCurrentStage());
        }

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

        if (pixel) {
            renderPixelArena(buffer, w, grassBottom, heroSprite, enemySprite);
        } else {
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
        }

        if (combatVisual.timingBarActive) {
            renderTimingBarOverlay(buffer, w, pixel ? 6 : grassBottom + 1);
        } else if (combatVisual.enemySliderActive) {
            renderEnemySliderOverlay(buffer, w, pixel ? 6 : grassBottom + 1);
        } else if (combatVisual.parryWindowActive) {
            renderParryOverlay(buffer, w, pixel ? 6 : grassBottom + 1);
        } else if (!compact) {
            renderCombatSpeechBubbles(buffer, w, 2);
        }

        if (combatVisual.battleIntroActive) {
            renderBattleIntroOverlay(buffer, w, h);
            return;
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
            String heroBadges = player.formatStatusBadges();
            buffer.drawText(5, statsY + 3, clip(String.format("ATK %d  %sDEF %d  %sCRIT %d%%  %s%d%s",
                player.getEffectiveAttack(),
                ascii ? "" : "\uF132 ", player.getEffectiveDefense(),
                ascii ? "" : "\uF0E7 ", Math.round(player.getEffectiveCritChance() * 100),
                ascii ? "Gold " : "\uF219 ", player.getGold(),
                heroBadges.isEmpty() ? "" : "  " + heroBadges), cardW - 4),
                heroBadges.isEmpty() ? ColorPalette.MUTED : ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);

            int rightX = 5 + cardW;
            String phaseBadge = activeEnemy.isPhaseTwo() ? " FASE 2" : "";
            String enemyHeader = (activeEnemy.isBoss() ? (ascii ? "[BOS" + phaseBadge + "] " : "\uF521 BOS" + phaseBadge + ": ") : "")
                + activeEnemy.getName() + " [" + activeEnemy.getElement().label + "]";
            buffer.drawStyledBox(rightX, statsY, cardW, 5, enemyHeader,
                activeEnemy.isPhaseTwo() ? ColorPalette.ARCANE : ColorPalette.DANGER, renderMode);
            buffer.drawText(rightX + 2, statsY + 1, String.format("%s%3d/%3d ", hpTag, activeEnemy.getHp(), activeEnemy.getEffectiveMaxHp()), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            buffer.drawBar(rightX + 16, statsY + 1, cardW - 19, activeEnemy.getHp(), activeEnemy.getEffectiveMaxHp(), hpColor(activeEnemy.getHpRatio()), renderMode);
            buffer.drawText(rightX + 2, statsY + 2, String.format("ATK %d  %sDEF %d  Lemah: %s",
                activeEnemy.getEffectiveAttack(), ascii ? "" : "\uF132 ", activeEnemy.getEffectiveDefense(),
                ElementalAffinity.weaknessHint(activeEnemy.getElement())),
                ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            buffer.drawPill(rightX + cardW - tierLabel.length() - 6, statsY + 2,
                " " + tierLabel.toUpperCase() + " ", ColorPalette.BG_DEFAULT, tierColor(profile.getTier()), renderMode);
            String enemyBadges = activeEnemy.formatStatusBadges();
            String statusLine;
            if (!enemyBadges.isEmpty()) {
                statusLine = "Status: " + enemyBadges;
            } else if (activeEnemy.isPhaseTwo() && activeEnemy.getPhaseStance() != null) {
                statusLine = "Fase 2: " + activeEnemy.getPhaseStance().getDisplayName();
            } else {
                statusLine = "Aksi Terakhir: " + (previousEnemyIntent != null ? previousEnemyIntent.getDisplayName() : "Mengamati polamu...");
            }
            buffer.drawText(rightX + 2, statsY + 3, clip(statusLine, cardW - 4),
                (!enemyBadges.isEmpty() || activeEnemy.isPhaseTwo()) ? ColorPalette.ARCANE : ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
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
                if (entry.contains("FASE 2!")) {
                    logColor = ColorPalette.ARCANE;
                } else if (entry.contains("CRITICAL") || entry.contains("KRITIS") || entry.contains("SANGAT EFEKTIF") || entry.contains("LEVEL UP") || entry.contains("BOS MITOLOGI")) {
                    logColor = ColorPalette.HIGHLIGHT;
                } else if (entry.contains("PARRIED") || entry.contains("DITANGKIS")) {
                    logColor = ColorPalette.BORDER;
                } else if (entry.contains("defeated") || entry.contains("dikalahkan") || entry.contains("fled")) {
                    logColor = ColorPalette.SUCCESS;
                } else if (entry.contains("fallen") || entry.contains("tumbang") || entry.contains("uses")) {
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

    private void renderTitleScene(ScreenBuffer buffer, int w, int h) {
        long time = System.currentTimeMillis();
        PixelCanvas c = new PixelCanvas(w - 2, h - 4);
        DungeonArt.arena(c, DungeonArt.DESERT, time);
        Sprite hero = spriteLoader.getOrLoadBuiltIn("hero");
        Sprite minotaur = spriteLoader.getOrLoadBuiltIn("minotaur");
        int floor = c.height() - 3;
        int bob = (int) ((time / 500) % 2);
        PixelArt.sprite(c, hero, 8, floor - hero.getHeight() * 2 + bob, 2, -1, 0);
        PixelArt.sprite(c, minotaur, c.width() - minotaur.getWidth() * 2 - 8,
            floor - minotaur.getHeight() * 2 + 1 - bob, 2, -1, 0);
        c.flush(buffer, 1, 2);
    }

    private void renderDungeon(ScreenBuffer buffer, int w, int h) {
        long time = System.currentTimeMillis();
        int panelW = 36;
        int panelX = w - panelW - 2;
        DungeonView.draw(buffer, 2, 4, panelX - 3, h - 10, worldMap, time,
            gearedHero(), spriteLoader.getOrLoadBuiltIn("goblin"));

        int bh = h >= 42 ? 3 : 1;
        int menuH = 4 * bh + 2;
        buffer.drawStyledBox(panelX, 2, panelW, menuH, "MENU", ColorPalette.HIGHLIGHT, renderMode);
        String[] labels = {"TAS [I]", "TOKO [P]", "KODEKS [C]", "ANALITIK [T]", "SIMPAN [V]",
            "SUARA [N]", "SULIT [F]", "KELUAR [Q]"};
        InputAction[] actions = {InputAction.OPEN_INVENTORY, InputAction.OPEN_SHOP, InputAction.OPEN_CODEX,
            InputAction.OPEN_TELEMETRY, InputAction.SAVE_GAME, InputAction.TOGGLE_SOUND,
            InputAction.TOGGLE_DIFFICULTY_MODE, InputAction.QUIT};
        TextColor[] colors = {ColorPalette.HIGHLIGHT, ColorPalette.SUCCESS, ColorPalette.HIGHLIGHT, ColorPalette.ARCANE,
            ColorPalette.BORDER, ColorPalette.BORDER, ColorPalette.FG_DEFAULT, ColorPalette.DANGER};
        for (int i = 0; i < labels.length; i++) {
            button(buffer, panelX + 2 + (i % 2) * 17, 3 + (i / 2) * bh, 15, bh, labels[i], colors[i], actions[i]);
        }

        int mapTop = 2 + menuH;
        buffer.drawStyledBox(panelX, mapTop, panelW, worldMap.getHeight() + 2, "PETA", ColorPalette.BORDER, renderMode);
        DungeonView.minimap(buffer, panelX + 4, mapTop + 1, worldMap, time);

        int y = mapTop + worldMap.getHeight() + 2;
        if (y + 12 <= h) {
            buffer.drawStyledBox(panelX, y, panelW, 12, "HERO & PET", ColorPalette.BORDER, renderMode);
            buffer.drawText(panelX + 2, y + 1, clip(player.getEquippedWeapon().getName() + " / "
                + player.getEquippedArmor().getName(), panelW - 4), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
            buffer.drawText(panelX + 2, y + 2, "ATK " + player.getEffectiveAttack() + "  DEF " + player.getEffectiveDefense(),
                ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            Pet pet = player.getActivePet();
            if (pet == null) {
                PixelCanvas portrait = new PixelCanvas(34, 8);
                portrait.clear(0x1C1630);
                PixelArt.sprite(portrait, gearedHero(), 6, 1, 1, -1, 0.0);
                portrait.flush(buffer, panelX + 1, y + 3);
            } else {
                petImage(buffer, pet, panelX + 1, y + 3, 0);
                String[] name = pet.getTitle().split(" ");
                for (int i = 0; i < name.length; i++) {
                    buffer.drawText(panelX + 24, y + 6 + i, name[i], ColorPalette.SUCCESS, ColorPalette.BG_DEFAULT);
                }
            }
        }

        if (pendingMonster == null) {
            buffer.drawStyledBox(1, h - 6, panelX - 2, 5, "INFO  |  Direktur: " + directorPlan.mode().getDisplayName(), ColorPalette.BORDER, renderMode);
            buffer.drawText(4, h - 4, clip(statusBanner, panelX - 8), ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
            buffer.drawText(4, h - 3, clip(directorPlan.summary(), panelX - 8), ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        }
    }

    private static String clip(String text, int max) {
        return text.length() > max ? text.substring(0, Math.max(0, max)) : text;
    }

    private Sprite gearedHero() {
        return HeroLook.build(spriteLoader.getOrLoadBuiltIn("hero"), player.getEquippedWeapon().getId(),
            player.getEquippedArmor().getId());
    }

    private void renderPixelArena(ScreenBuffer buffer, int w, int bottomRow, Sprite hero, Sprite enemy) {
        long time = System.currentTimeMillis();
        CombatVisualState v = combatVisual;
        PixelCanvas c = new PixelCanvas(w - 2, bottomRow);
        DungeonArt.arena(c, DungeonArt.theme(worldMap.getTheme()), time);

        // Scale2x gives the same size as doubling, with smoother edges, in every pixel mode.
        int scale = 1;
        // Hero dan antek 3/4 ukuran lama; hanya bos yang tetap besar.
        hero = shrink(PixelArt.upscale(hero));
        enemy = activeEnemy.isBoss()
            ? PixelArt.upscale(BossArt.sprite(worldMap.getTheme()))
            : shrink(PixelArt.upscale(enemy));
        int floor = c.height() - 3;
        int margin = Math.max(4, c.width() / 12);
        int bob = (int) ((time / 450) % 2);

        // The animation state counts in cells; stretch it into a readable lunge.
        int heroX = margin + v.heroOffsetX * 4 + v.shake;
        int enemyX = c.width() - margin - enemy.getWidth() * scale + v.enemyOffsetX * 4 + v.shake;
        int heroY = floor - hero.getHeight() * scale + bob;
        int enemyY = floor - enemy.getHeight() * scale + 1 - bob;

        if (activeEnemy.isBoss()) {
            c.glow(enemyX + enemy.getWidth() * scale / 2, floor - enemy.getHeight() * scale / 2, 24, 0xFF3020, 0.45);
        }
        Pet pet = player.getActivePet();
        if (pet != null) {
            int petX = Math.min(heroX + hero.getWidth() * scale + 2, enemyX - 21);
            int petY = floor - 18 - 2 * bob;
            c.glow(petX + 10, petY + 8, 14, pet == Pet.NAGA_ES ? 0x60D0FF : 0xFFB040, 0.35);
            PixelArt.sprite(c, PetArt.sprite(pet.ordinal()), petX, petY, 1, -1, 0.0);
        }
        int armorLevel = HeroLook.armorLevel(player.getEquippedArmor().getId());
        if (armorLevel > 1) {
            c.glow(heroX + HeroLook.BODY_CENTER * 3 / 2, floor - 14, 20, armorLevel == 2 ? 0x90C0FF : 0xFFC830,
                armorLevel == 2 ? 0.25 : 0.45);
        }
        shadow(c, heroX, floor, hero.getWidth() * scale);
        shadow(c, enemyX, floor, enemy.getWidth() * scale);
        PixelArt.sprite(c, hero, heroX, heroY, scale,
            v.heroFlash == null ? -1 : PixelArt.flashRgb(v.heroFlash), v.heroDissolve);
        PixelArt.sprite(c, enemy, enemyX, enemyY, scale,
            v.enemyFlash == null ? -1 : PixelArt.flashRgb(v.enemyFlash), v.enemyDissolve);

        int heroCx = heroX + HeroLook.BODY_CENTER * 3 / 2;
        int enemyCx = enemyX + enemy.getWidth() * scale / 2;
        int heroCy = heroY + hero.getHeight() * scale / 2;
        int enemyCy = enemyY + enemy.getHeight() * scale / 2;

        if (player.isDefending()) {
            CombatFx.draw(c, CombatFx.Kind.SHIELD, 0.3, false, heroCx, heroCy, heroCx);
        }
        Element element = v.fxOnEnemy ? v.element : Element.ofTheme(worldMap.getTheme());
        int hitX = v.fxOnEnemy ? enemyCx : heroCx;
        int hitY = v.fxOnEnemy ? enemyCy : heroCy;
        if (v.fx == CombatFx.Kind.SLASH && v.fxOnEnemy) {
            String weaponId = player.getEquippedWeapon().getId();
            WeaponFx.draw(c, HeroLook.styleOf(weaponId), element, v.fxProgress, v.fxCrit, hitX, hitY, heroCx);
        } else {
            CombatFx.draw(c, v.fx, v.fxProgress, v.fxCrit, hitX, hitY, v.fxOnEnemy ? heroCx : enemyCx, element);
        }
        boolean hit = v.fx == CombatFx.Kind.SLASH || v.fx == CombatFx.Kind.CLAW
            || (v.fx == CombatFx.Kind.FIREBALL && v.fxProgress >= 0.45);
        if (hit) {
            CombatFx.elemental(c, element, v.fxProgress, hitX, hitY);
        }

        int rise = (int) Math.round(v.fxProgress * 5);
        popupNumber(c, v.enemyPopup, enemyCx, 9 - rise, v.fxCrit ? 0xFFD84A : 0xFFFFFF);
        popupNumber(c, v.heroPopup, heroCx, 9 - rise, 0xFF6060);
        c.flush(buffer, 1, 1);

        popupLabel(buffer, v.heroPopup, 1 + heroCx, v.heroPopupColor, w);
        popupLabel(buffer, v.enemyPopup, 1 + enemyCx, v.enemyPopupColor, w);
        if (v.heroPopup == null && player.isDefending()) {
            popupLabel(buffer, "SHIELD GUARD", 1 + heroCx, ColorPalette.BORDER, w);
        }
        if (v.enemyPopup == null) {
            String hint = activeEnemy.isDefending() ? "ENEMY GUARD" : enemyTacticHint(activeEnemy);
            popupLabel(buffer, hint, 1 + enemyCx, activeEnemy.isDefending() ? ColorPalette.HIGHLIGHT : ColorPalette.DANGER, w);
        }
    }

    private static Sprite shrink(Sprite s) {
        return PixelArt.resize(s, s.getWidth() * 3 / 4, s.getHeight() * 3 / 4);
    }

    private static void shadow(PixelCanvas c, int x, int floor, int width) {
        for (int dy = -1; dy <= 1; dy++) {
            int inset = dy == 0 ? 0 : 3;
            for (int px = x + inset; px < x + width - inset; px++) {
                c.blend(px, floor + dy, 0x000000, 0.5);
            }
        }
    }

    /** Draws the last signed number found in a popup string as big pixel digits. */
    private static void popupNumber(PixelCanvas c, String popup, int cx, int y, int rgb) {
        if (popup == null) {
            return;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[-+]\\d+").matcher(popup);
        String last = null;
        while (m.find()) {
            last = m.group();
        }
        if (last != null) {
            PixelArt.number(c, last, cx, Math.max(1, y), rgb, 2);
        }
    }

    private static void popupLabel(ScreenBuffer buffer, String text, int cx, TextColor color, int w) {
        if (text == null) {
            return;
        }
        String label = " " + text + " ";
        int x = Math.max(2, Math.min(w - label.length() - 2, cx - label.length() / 2));
        buffer.drawText(x, 1, label, color, ColorPalette.BG_DEFAULT);
    }

    private static final InputAction[] NUMBERS = {InputAction.OPTION_1, InputAction.OPTION_2, InputAction.OPTION_3,
        InputAction.OPTION_4, InputAction.OPTION_5, InputAction.OPTION_6, InputAction.OPTION_7,
        InputAction.OPTION_8, InputAction.OPTION_9};

    private void renderCombatMenuOptions(ScreenBuffer buffer, int x, int y) {
        // Fit two columns inside the ACTIONS panel (left part of the screen).
        int room = buffer.getHeight() - y;
        int each = Math.max(18, Math.min(26, (buffer.getWidth() / 2 - 8) / 2));
        if (combatSubMenu == CombatSubMenu.ROOT) {
            int bh = 1;
            int gap = room >= 7 ? 2 : 1;
            button(buffer, x, y, each, bh, "SERANG [1]", ColorPalette.DANGER, InputAction.OPTION_1);
            button(buffer, x + each + 2, y, each, bh, "JURUS [2]", ColorPalette.HIGHLIGHT, InputAction.OPTION_2);
            button(buffer, x, y + gap, each, bh, "RAMUAN [3]", ColorPalette.SUCCESS, InputAction.OPTION_3);
            button(buffer, x + each + 2, y + gap, each, bh, "BERTAHAN [4]", ColorPalette.BORDER, InputAction.OPTION_4);
            button(buffer, x, y + 2 * gap, each, bh, "KABUR [5]", ColorPalette.FG_DEFAULT, InputAction.OPTION_5);
            if (room >= 3 * gap + 1) {
                buffer.drawText(x, y + 3 * gap, "Klik / SPASI saat meter di tengah", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            }
            return;
        }
        List<String> labels = new ArrayList<>();
        List<Boolean> ready = new ArrayList<>();
        if (combatSubMenu == CombatSubMenu.ABILITIES) {
            for (Ability a : player.getAbilities()) {
                labels.add(a.getName() + " " + a.getMpCost() + "MP" + (a.isReady() ? "" : " CD" + a.getRemainingCooldown()));
                ready.add(a.isReady() && player.getMp() >= a.getMpCost());
            }
        } else {
            for (Inventory.Slot slot : player.getInventory().getConsumables()) {
                labels.add(slot.item().getName() + " x" + slot.quantity());
                ready.add(true);
            }
        }
        for (int i = 0; i < labels.size() && i < NUMBERS.length; i++) {
            button(buffer, x + (i % 2) * (each + 2), y + i / 2, each, 1, (i + 1) + ". " + labels.get(i),
                !ready.get(i) ? ColorPalette.STONE_DARK : i % 4 == 0 || i % 4 == 3 ? ColorPalette.HIGHLIGHT : ColorPalette.BORDER,
                NUMBERS[i]);
        }
        button(buffer, x, y + Math.min(6, (labels.size() + 1) / 2 + 1), each, 1, "KEMBALI [Esc]",
            ColorPalette.DANGER, InputAction.CANCEL);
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
            case "minotaur" -> "[BOS TERAKHIR: Penguasa Gunung Api]";
            default -> "[Tactical Foe]";
        };
    }

    private void renderInventory(ScreenBuffer buffer) {
        int w = buffer.getWidth();
        int h = buffer.getHeight();
        if (renderMode != RenderMode.PLAIN_ASCII && w >= 120 && h >= 42) {
            renderBag(buffer, w, h);
            return;
        }
        buffer.drawStyledBox(0, 0, w, h, "INVENTORY & EQUIPMENT", ColorPalette.BORDER, renderMode);
        buffer.drawText(4, 2, "Equipped Weapon: " + player.getEquippedWeapon().getName()
            + " (ATK " + player.getEffectiveAttack() + ", +" + Math.round(player.getEquippedWeapon().getCritBonus() * 100) + "% Crit)",
            ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        buffer.drawText(4, 3, "Equipped Armor : " + player.getEquippedArmor().getName()
            + " (DEF " + player.getEffectiveDefense() + ", +" + player.getEquippedArmor().getMaxHpBonus() + " Max HP)",
            ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);

        button(buffer, 4, 4, 20, 1, "KEMBALI [Esc]", ColorPalette.DANGER, InputAction.CANCEL);
        List<Inventory.Slot> ordered = new ArrayList<>();
        ordered.addAll(bagItems().stream().skip(bagPage * 9L).toList());
        buffer.drawText(28, 4, "Kiri/Kanan: ramuan atau senjata", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);

        for (int i = 0; i < ordered.size() && i < 9; i++) {
            Inventory.Slot s = ordered.get(i);
            boolean potion = s.item() instanceof Potion;
            button(buffer, 4, 6 + i * 2, 36, 1, (i + 1) + ". " + (potion ? "PAKAI " : "PASANG ") + s.item().getName() + " x" + s.quantity(),
                potion ? ColorPalette.SUCCESS : ColorPalette.BORDER, NUMBERS[i]);
            buffer.drawText(42, 6 + i * 2, clip(s.item().getDescription(), w - 44), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        }
        if (ordered.isEmpty()) {
            buffer.drawText(4, 7, "(Inventory is empty)", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        }
        buffer.drawText(4, h - 2, statusBanner, ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    private void renderBag(ScreenBuffer buffer, int w, int h) {
        buffer.drawStyledBox(0, 0, 46, h, "HERO Lv." + player.getLevel(), ColorPalette.HIGHLIGHT, renderMode);
        buffer.drawStyledBox(47, 0, w - 47, h, "TAS", ColorPalette.BORDER, renderMode);

        Sprite hero = PixelArt.upscale(gearedHero());
        PixelCanvas c = new PixelCanvas(44, 16);
        c.clear(0x1C1630);
        PixelArt.sprite(c, hero, (c.width() - hero.getWidth()) / 2,
            Math.max(0, c.height() - hero.getHeight() - 1), 1, -1, 0.0);
        c.flush(buffer, 1, 2);
        String[] stats = {
            "Senjata : " + player.getEquippedWeapon().getName(),
            "Baju    : " + player.getEquippedArmor().getName(),
            "HP " + player.getHp() + "/" + player.getEffectiveMaxHp() + "   MP " + player.getMp() + "/" + player.getMaxMp(),
            "ATK " + player.getEffectiveAttack() + "   DEF " + player.getEffectiveDefense() + "   Gold " + player.getGold()
        };
        for (int i = 0; i < stats.length; i++) {
            buffer.drawText(3, 19 + i, clip(stats[i], 41), ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        }
        Pet pet = player.getActivePet();
        buffer.drawText(3, 24, "Pet     : " + (pet == null ? "belum ada" : pet.getTitle()),
            ColorPalette.SUCCESS, ColorPalette.BG_DEFAULT);
        if (pet != null) {
            petImage(buffer, pet, 12, 26, 0);
        }
        button(buffer, 8, h - 4, 30, 3, "KEMBALI [Esc]", ColorPalette.DANGER, InputAction.CANCEL);

        button(buffer, 50, 2, 24, 3, "RAMUAN", bagShowsGear ? ColorPalette.STONE_DARK : ColorPalette.SUCCESS,
            InputAction.LEFT);
        button(buffer, 76, 2, 24, 3, "SENJATA", bagShowsGear ? ColorPalette.HIGHLIGHT : ColorPalette.STONE_DARK,
            InputAction.RIGHT);
        buffer.drawText(103, 3, "Panah kiri/kanan: ganti tab", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        List<Inventory.Slot> ordered = bagItems();
        bagPage = Math.min(bagPage, Math.max(0, ordered.size() - 1) / 9);
        int first = bagPage * 9;
        for (int i = 0; i < 9 && first + i < ordered.size(); i++) {
            Inventory.Slot s = ordered.get(first + i);
            int y = 5 + i * 4;
            boolean potion = s.item() instanceof Potion;
            itemIcon(buffer, s.item(), 50, y);
            button(buffer, 61, y, 34, 3, "[" + (i + 1) + "] " + (potion ? "" : "PASANG ") + s.item().getName()
                + (potion ? " x" + s.quantity() : ""),
                potion ? ColorPalette.SUCCESS : ColorPalette.BORDER, NUMBERS[i]);
            buffer.drawText(98, y + 1, clip(s.item().getDescription(), w - 100),
                ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);
        }
        if (ordered.isEmpty()) {
            buffer.drawText(50, 7, "Masih kosong. Buka peti harta di peta.", ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        }
        if (ordered.size() > 9) {
            button(buffer, 103, h - 2, 26, 1, "HALAMAN BERIKUTNYA", ColorPalette.BORDER, InputAction.DOWN);
            buffer.drawText(50, h - 1, " Halaman " + (bagPage + 1) + " (panah atas/bawah) ",
                ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
        }
        buffer.drawText(50, h - 2, clip(statusBanner, w - 52), ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
    }

    /** Ikon pixel 8x6: botol ramuan (merah HP, biru MP), pedang, atau baju zirah. */
    private void itemIcon(ScreenBuffer buffer, Object item, int col, int row) {
        String[] art;
        int liquid = 0xE04050;
        if (item instanceof Potion potion) {
            art = new String[] {"...ww...", "...ss...", "..wwww..", ".wllllw.", ".wllllw.", "..wwww.."};
            if (potion.getName().contains("Mana")) {
                liquid = 0x4080FF;
            } else if (!potion.getName().contains("HP") && !potion.getName().contains("Health")) {
                liquid = 0xC060E0;
            }
        } else if (item instanceof com.adaptiverpg.inventory.Weapon) {
            art = new String[] {"......ww", ".....ww.", "y...ww..", ".y.ww...", "..y.....", ".s.y...."};
        } else {
            art = new String[] {"ww....ww", "wggggggw", ".gyyyyg.", "..gggg..", "..gggg..", "..ssss.."};
        }
        PixelCanvas c = new PixelCanvas(8, 3);
        c.clear(0x1C1630);
        for (int y = 0; y < art.length; y++) {
            for (int x = 0; x < art[y].length(); x++) {
                int rgb = switch (art[y].charAt(x)) {
                    case 'w' -> 0xE8E8F0;
                    case 's' -> 0x9A6A3A;
                    case 'l' -> liquid;
                    case 'y' -> 0xF0C040;
                    case 'g' -> 0x8890A8;
                    default -> -1;
                };
                if (rgb >= 0) {
                    c.set(x, y, rgb);
                }
            }
        }
        c.flush(buffer, col, row);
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
        button(buffer, 4, h - 5, 30, 3, "LANJUT [Enter]", ColorPalette.HIGHLIGHT, InputAction.CONFIRM);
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
