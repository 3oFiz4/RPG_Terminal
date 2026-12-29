package com.adaptiverpg.engine;

import com.adaptiverpg.analytics.DifficultyProfile;
import com.adaptiverpg.audio.MusicPlayer;
import com.adaptiverpg.combat.CombatAction;
import com.adaptiverpg.combat.CombatEngine;
import com.adaptiverpg.combat.CombatResult;
import com.adaptiverpg.combat.StatusEffect;
import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.input.InputHandler;
import com.adaptiverpg.renderer.ColorPalette;
import com.adaptiverpg.renderer.CombatFx;
import com.adaptiverpg.renderer.RenderMode;
import com.adaptiverpg.renderer.TerminalRenderer;
import com.googlecode.lanterna.TextColor;
import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.input.MouseAction;
import com.googlecode.lanterna.input.MouseActionType;

import java.io.IOException;
import java.util.Objects;
import java.util.Random;

/**
 * Event-driven turn-based game loop with Bayesian-scaled multi-stage player strike sliders,
 * enemy parry & enemy attack sliders, reactive player parry, animations, and sound cues.
 */
public final class GameLoop {

    private record TimingResult(
        double multiplier,
        boolean guaranteedCrit,
        String label,
        TextColor color,
        int yellowHits,
        int totalStages
    ) {}

    private record EnemyTimingResult(double multiplier, boolean perfect) {}

    private final GameEngine engine;
    private final TerminalRenderer renderer;
    private final InputHandler inputHandler;
    private final Random random = new Random();
    private final MusicPlayer music;

    public GameLoop(GameEngine engine, TerminalRenderer renderer, InputHandler inputHandler) {
        this.engine = Objects.requireNonNull(engine);
        this.renderer = Objects.requireNonNull(renderer);
        this.inputHandler = Objects.requireNonNull(inputHandler);
        inputHandler.onClick(engine::actionAt);
        this.music = new MusicPlayer(() -> engine.getSoundManager().isEnabled());
    }

    public void run() throws IOException {
        renderer.initialize();
        try {
            while (engine.isRunning()) {
                if (renderer.handleResizeIfNeeded()) {
                    engine.markDirty();
                }
                if (engine.isDirty()) {
                    renderFrame();
                    engine.clearDirty();
                }
                // Layar VICTORY tampil sebentar lalu langsung kembali ke map.
                if (engine.getState() == GameState.VICTORY) {
                    long end = System.currentTimeMillis() + 2000L;
                    while (System.currentTimeMillis() < end) {
                        renderFrame();
                        sleepQuietly(50L);
                    }
                    engine.transitionTo(GameState.EXPLORATION);
                    continue;
                }
                if (engine.getState() == GameState.COMBAT && engine.consumePendingBattleIntro()) {
                    playBattleIntroAnimation();
                    continue;
                }
                if (engine.isNameEntryOpen()) {
                    handleNameEntryFrame();
                    continue;
                }
                InputAction action = awaitAction();
                if (action == InputAction.QUIT) {
                    engine.handleInput(action);
                    break;
                }

                if (engine.getState() == GameState.COMBAT) {
                    CombatAction timedAction = engine.resolveTimedOffensiveAction(action);
                    if (timedAction != null) {
                        runInteractiveCombatTurn(timedAction);
                        continue;
                    }
                }
                handleWithEffects(action);
            }
        } finally {
            music.close();
            renderer.close();
        }
    }

    private void handleNameEntryFrame() throws IOException {
        long lastFrame = System.currentTimeMillis();
        while (engine.isNameEntryOpen() && engine.isRunning()) {
            KeyStroke raw = inputHandler.pollRawKey();
            if (raw != null) {
                if (raw instanceof MouseAction mouse) {
                    if (mouse.getActionType() == MouseActionType.CLICK_DOWN) {
                        InputAction clickAct = engine.actionAt(mouse.getPosition().getColumn(), mouse.getPosition().getRow());
                        if (clickAct != InputAction.NONE) {
                            engine.handleInput(clickAct);
                            break;
                        }
                    }
                } else {
                    engine.handleNameEntryKey(raw);
                    break;
                }
            }
            if (renderer.handleResizeIfNeeded() || System.currentTimeMillis() - lastFrame >= 300L) {
                renderFrame();
                lastFrame = System.currentTimeMillis();
            }
            sleepQuietly(15L);
        }
    }

    private void playBattleIntroAnimation() throws IOException {
        if (engine.getActiveEnemy() == null || engine.getRenderMode() == RenderMode.PLAIN_ASCII) {
            return;
        }
        boolean boss = engine.getActiveEnemy().isBoss();
        String title = engine.getActiveEnemy().getName();
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        int frames = boss ? 28 : 18;
        long frameMs = boss ? 42L : 34L;
        engine.getSoundManager().playEncounter();

        for (int i = 0; i <= frames; i++) {
            double p = (double) i / frames;
            visual.setBattleIntro(true, p, boss, title);
            if (boss && p < 0.25) {
                visual.setShake(i % 2 == 0 ? 2 : -2);
            } else {
                visual.setShake(0);
            }
            if (p > 0.65) {
                double slide = 1.0 - ((p - 0.65) / 0.35);
                visual.setHeroOffsetX((int) Math.round(-6 * slide));
                visual.setEnemyOffsetX((int) Math.round(6 * slide));
            }
            renderFrame();
            sleepQuietly(frameMs);
        }
        visual.setBattleIntro(false, 1.0, boss, title);
        visual.setHeroOffsetX(0);
        visual.setEnemyOffsetX(0);
        visual.setShake(0);
        engine.markDirty();
    }

    private static final long IDLE_FRAME_MS = 130L;

    /** Waits for a key while keeping torches, sprites and portals animated. */
    private InputAction awaitAction() throws IOException {
        long lastFrame = System.currentTimeMillis();
        while (true) {
            InputAction action = inputHandler.pollNextAction();
            if (action != InputAction.NONE) {
                return action;
            }
            if (renderer.handleResizeIfNeeded()) {
                renderFrame();
            }
            GameState state = engine.getState();
            boolean animated = engine.getRenderMode() != RenderMode.PLAIN_ASCII
                && (state == GameState.MAIN_MENU || state == GameState.EXPLORATION || state == GameState.COMBAT
                || state == GameState.GAME_OVER);
            if (animated && System.currentTimeMillis() - lastFrame >= IDLE_FRAME_MS) {
                renderFrame();
                lastFrame = System.currentTimeMillis();
            }
            sleepQuietly(15L);
        }
    }

    /** Adds heal / damage effects to turns that resolve without a timing mini-game. */
    private void handleWithEffects(InputAction action) throws IOException {
        boolean fighting = engine.getState() == GameState.COMBAT;
        int hpBefore = engine.getPlayer().getHp();
        engine.handleInput(action);
        if (!fighting || engine.getState() != GameState.COMBAT
            || engine.getRenderMode() == RenderMode.PLAIN_ASCII) {
            return;
        }
        int delta = engine.getPlayer().getHp() - hpBefore;
        if (delta == 0) {
            return;
        }
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        visual.setHeroPopup((delta > 0 ? "+" : "") + delta, delta > 0 ? ColorPalette.SUCCESS : ColorPalette.DANGER);
        playFx(delta > 0 ? CombatFx.Kind.HEAL : CombatFx.Kind.CLAW, false, false);
        visual.reset();
        engine.markDirty();
    }

    private void playFx(CombatFx.Kind kind, boolean onEnemy, boolean crit) throws IOException {
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        int frames = 16;
        boolean heavy = crit || kind == CombatFx.Kind.CLAW || kind == CombatFx.Kind.FIREBALL;
        // A fireball has already flown; only its explosion is left to play.
        int first = kind == CombatFx.Kind.FIREBALL ? 8 : 0;
        for (int i = first; i <= frames; i++) {
            double p = (double) i / frames;
            visual.setFx(kind, p, onEnemy, crit);
            double impact = kind == CombatFx.Kind.FIREBALL ? p - 0.45 : p;
            boolean shaking = heavy && impact >= 0 && impact < 0.4;
            visual.setShake(shaking ? (i % 2 == 0 ? 2 : -2) : 0);
            if (impact > 0.22) {
                visual.setEnemyFlash(null);
                visual.setHeroFlash(null);
            }
            renderFrame();
            sleepQuietly(38L);
        }
        visual.setFx(CombatFx.Kind.NONE, 1.0, onEnemy, false);
        visual.setShake(0);
    }

    private void playFireballFlight() throws IOException {
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        for (int i = 0; i < 8; i++) {
            visual.setFx(CombatFx.Kind.FIREBALL, i * 0.45 / 8, true, false);
            renderFrame();
            sleepQuietly(38L);
        }
    }

    private void playDeath(boolean enemy) throws IOException {
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        for (int i = 1; i <= 10; i++) {
            if (enemy) {
                visual.setEnemyDissolve(i / 10.0);
            } else {
                visual.setHeroDissolve(i / 10.0);
            }
            renderFrame();
            sleepQuietly(35L);
        }
    }

    private void runInteractiveCombatTurn(CombatAction action) throws IOException {
        long reactionMs = engine.consumeCombatReactionMs();
        int levelBefore = engine.getPlayer().getLevel();
        engine.closeCombatSubMenu();

        DifficultyProfile profile = engine.getDifficultyController().getCurrentProfile();
        TimingResult timing = runStrikeTimingMiniGame(action, profile);
        engine.recordInteractiveSliderOutcome(timing.yellowHits(), timing.totalStages());

        boolean playerWasPerfect = timing.yellowHits() == timing.totalStages();
        boolean enemyParried = runEnemyParrySlider(profile, playerWasPerfect);

        CombatEngine.PlayerPhaseOutcome playerPhase = engine.executeInteractivePlayerPhase(
            action,
            timing.multiplier(),
            timing.guaranteedCrit(),
            enemyParried
        );

        animatePlayerAttack(action, playerPhase, timing, enemyParried);

        CombatResult finalResult;
        if (playerPhase.isEncounterEnded()) {
            finalResult = playerPhase.terminalResult();
            if (engine.getPlayer().getLevel() > levelBefore) {
                engine.getSoundManager().playLevelUp();
                engine.pushLog("LEVEL UP! Hero reached Lv." + engine.getPlayer().getLevel() + "! HP & MP restored!");
            }
        } else if (engine.getActiveEnemy().hasStatus(StatusEffect.FREEZE)) {
            // Musuh membeku: langsung proses fase musuh tanpa slider serangan/parry.
            finalResult = engine.executeInteractiveEnemyPhase(playerPhase, false, 1.0, false);
        } else {
            EnemyTimingResult enemyTiming = runEnemyAttackSlider(profile);
            boolean playerParried = runParryWindow(profile);
            engine.recordInteractiveParryOutcome(playerParried);
            finalResult = engine.executeInteractiveEnemyPhase(
                playerPhase,
                playerParried,
                enemyTiming.multiplier(),
                enemyTiming.perfect()
            );
            animateEnemyAttack(finalResult, playerParried, enemyTiming.perfect());
        }

        if (engine.getRenderMode() != RenderMode.PLAIN_ASCII) {
            if (finalResult.getStatus() == CombatResult.Status.PLAYER_VICTORY) {
                playDeath(true);
            } else if (finalResult.getStatus() == CombatResult.Status.PLAYER_DEFEAT) {
                playDeath(false);
            }
        }
        engine.getCombatVisual().reset();
        engine.finalizeInteractiveTurn(action, finalResult, reactionMs);
    }

    private TimingResult runStrikeTimingMiniGame(CombatAction action, DifficultyProfile profile) throws IOException {
        int totalStages = profile.getAttackSliderCount(action, engine.getActiveEnemy().isBoss());
        if (engine.isAutoPerfectCheatEnabled()) {
            engine.getSoundManager().playStrikeStageHit(totalStages, true);
            return new TimingResult(1.65, true, "SEMPURNA! (" + totalStages + "/" + totalStages + ")",
                ColorPalette.HIGHLIGHT, totalStages, totalStages);
        }
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        double baseSpeed = profile.getAttackSliderSpeedMultiplier();
        double yellowHalfWidth = profile.getYellowZoneHalfWidth();
        int[] stageResults = new int[totalStages];
        int yellowHits = 0;

        String titlePrefix = "fireball".equals(action.getAbilityId()) ? "CHANNEL FIREBALL" : "MULTI-STRIKE";
        String title = titlePrefix + " [" + profile.getTier().getDisplayName() + "] - Match ALL YELLOW bars!";

        for (int stage = 0; stage < totalStages && engine.isRunning(); stage++) {
            drainInputQueue();
            double targetCenter = (stage == 0) ? 0.50 : (0.26 + random.nextDouble() * 0.48);
            double stageSpeed = baseSpeed * (1.0 + stage * 0.14);
            double halfCycleMs = Math.max(260.0, 920.0 / stageSpeed);

            long startMs = System.currentTimeMillis();
            long maxMs = 2400L;
            double cursor = 0.0;
            boolean lockedByPlayer = false;

            while (true) {
                long elapsed = System.currentTimeMillis() - startMs;
                if (elapsed >= maxMs) {
                    cursor = 0.0;
                    break;
                }
                double cycle = (elapsed / halfCycleMs) % 2.0;
                cursor = cycle <= 1.0 ? cycle : (2.0 - cycle);

                visual.setTimingBar(true, cursor, targetCenter, yellowHalfWidth, stage + 1, totalStages, stageResults, title);
                renderFrame();

                InputAction polled = inputHandler.pollNextAction();
                if (polled == InputAction.TIMED_ACTION || polled == InputAction.CONFIRM) {
                    lockedByPlayer = true;
                    break;
                }
                if (polled == InputAction.QUIT) {
                    engine.handleInput(InputAction.QUIT);
                    break;
                }
                sleepQuietly(22L);
            }

            boolean matchedYellow = lockedByPlayer && Math.abs(cursor - targetCenter) <= yellowHalfWidth;
            stageResults[stage] = matchedYellow ? 1 : -1;
            if (matchedYellow) {
                yellowHits++;
            }
            engine.getSoundManager().playStrikeStageHit(stage, matchedYellow);

            visual.setTimingBar(true, cursor, targetCenter, yellowHalfWidth, stage + 1, totalStages, stageResults, title);
            renderFrame();
            sleepQuietly(120L);
        }

        visual.setTimingBar(false, 0.5, 0.5, yellowHalfWidth, 1, 1, null, null);

        if (yellowHits == totalStages) {
            double perfectMult = 1.50 + (totalStages >= 3 ? 0.15 : 0.0);
            return new TimingResult(perfectMult, true, "PERFECT! (" + yellowHits + "/" + totalStages + ")",
                ColorPalette.HIGHLIGHT, yellowHits, totalStages);
        }
        if (yellowHits > 0) {
            double ratio = (double) yellowHits / totalStages;
            double mult = 0.95 + (ratio * 0.35);
            String rank = ratio >= 0.5 ? "GREAT!" : "GOOD";
            return new TimingResult(mult, false, rank + " (" + yellowHits + "/" + totalStages + ")",
                ColorPalette.SUCCESS, yellowHits, totalStages);
        }
        return new TimingResult(0.75, false, "MISS! (0/" + totalStages + ")",
            ColorPalette.DANGER, yellowHits, totalStages);
    }

    private boolean runEnemyParrySlider(DifficultyProfile profile, boolean playerWasPerfect) throws IOException {
        if (engine.isAutoPerfectCheatEnabled()) {
            return false;
        }
        boolean isBoss = engine.getActiveEnemy().isBoss();
        boolean shocked = engine.getActiveEnemy().hasStatus(StatusEffect.SHOCK);
        boolean counterStance = engine.getActiveEnemy().isPhaseTwo()
            && engine.getActiveEnemy().getPhaseStance() == com.adaptiverpg.ai.BossPhaseStance.COUNTER_STRIKE;
        double baseAttempt = profile.getEnemyParryAttemptChance(isBoss) + (counterStance ? 0.15 : 0.0);
        double attemptChance = Math.min(0.80, baseAttempt) * (shocked ? 0.45 : 1.0);
        if (random.nextDouble() >= attemptChance) {
            return false;
        }

        double baseSuccess = profile.getEnemyParrySuccessChance(isBoss, playerWasPerfect) + (counterStance ? 0.12 : 0.0);
        double successChance = Math.min(0.90, baseSuccess) * (shocked ? 0.55 : 1.0);
        boolean willParry = random.nextDouble() < successChance;
        double targetCenter = 0.55;
        double yellowHalf = 0.11;
        double stopCursor = willParry
            ? targetCenter + ((random.nextDouble() - 0.5) * yellowHalf * 1.3)
            : (random.nextBoolean() ? 0.22 : 0.84);

        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        String title = engine.getActiveEnemy().getName().toUpperCase() + " PARRY REFLEX!";
        int steps = 10;
        for (int i = 0; i <= steps; i++) {
            double c = (stopCursor * i) / steps;
            visual.setEnemySlider(true, c, targetCenter, yellowHalf, title, "Enemy attempting to parry your strike...");
            renderFrame();
            sleepQuietly(28L);
        }

        if (willParry) {
            engine.getSoundManager().playParry();
        } else {
            engine.getSoundManager().playStrikeStageHit(0, false);
        }
        String resultMsg = willParry ? "ENEMY PARRIED! (-45% DMG)" : "Enemy missed the Yellow bar!";
        visual.setEnemySlider(true, stopCursor, targetCenter, yellowHalf, title, resultMsg);
        renderFrame();
        sleepQuietly(160L);
        visual.setEnemySlider(false, 0.0, targetCenter, yellowHalf, null, "");
        return willParry;
    }

    private EnemyTimingResult runEnemyAttackSlider(DifficultyProfile profile) throws IOException {
        double mastery = profile.getEnemySliderMastery();
        double roll = random.nextDouble();
        double targetCenter = 0.45 + random.nextDouble() * 0.25;
        double yellowHalf = 0.11;

        double stopCursor;
        double multiplier;
        boolean perfect;
        String resultStatus;

        if (roll < mastery * 0.65) {
            stopCursor = targetCenter + ((random.nextDouble() - 0.5) * yellowHalf * 1.2);
            multiplier = 1.32;
            perfect = true;
            resultStatus = "ENEMY PERFECT! (1.32x DMG)";
        } else if (roll < mastery) {
            double side = random.nextBoolean() ? 1.0 : -1.0;
            stopCursor = Math.max(0.15, Math.min(0.85, targetCenter + side * (yellowHalf + 0.08)));
            multiplier = 1.12;
            perfect = false;
            resultStatus = "ENEMY GREAT! (1.12x DMG)";
        } else {
            stopCursor = random.nextBoolean() ? 0.14 : 0.88;
            multiplier = 0.78;
            perfect = false;
            resultStatus = "ENEMY MISSED YELLOW! (0.78x DMG)";
        }

        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        String title = engine.getActiveEnemy().getName().toUpperCase() + " STRIKE SLIDER [" + profile.getTier().getDisplayName() + "]";
        long sweepMs = profile.getEnemySliderSweepDurationMs();
        int steps = 14;
        long stepMs = Math.max(16L, sweepMs / steps);

        for (int i = 0; i <= steps; i++) {
            double c = (stopCursor * i) / steps;
            visual.setEnemySlider(true, c, targetCenter, yellowHalf, title, "Enemy aiming at the Yellow bar...");
            renderFrame();
            sleepQuietly(stepMs);
        }

        engine.getSoundManager().playStrikeStageHit(perfect ? 2 : 0, perfect);
        visual.setEnemySlider(true, stopCursor, targetCenter, yellowHalf, title, resultStatus);
        renderFrame();
        sleepQuietly(150L);
        visual.setEnemySlider(false, 0.0, targetCenter, yellowHalf, null, "");

        return new EnemyTimingResult(multiplier, perfect);
    }

    private boolean runParryWindow(DifficultyProfile profile) throws IOException {
        if (engine.isAutoPerfectCheatEnabled()) {
            engine.getSoundManager().playParry();
            return true;
        }
        drainInputQueue();
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        long sweepMs = profile.getParrySweepDurationMs();
        double targetCenter = 0.42 + random.nextDouble() * 0.34;
        boolean shocked = engine.getActiveEnemy().hasStatus(StatusEffect.SHOCK);
        double yellowHalf = Math.min(0.24, profile.getParryYellowHalfWidth() * (shocked ? 1.38 : 1.0));
        String prompt = shocked
            ? "!! " + engine.getActiveEnemy().getName() + " TERKEJUT! Zona PARRY melebar — tekan [SPASI] di KUNING! !!"
            : "!! " + engine.getActiveEnemy().getName() + " menyerang! Tekan [SPASI] di KUNING untuk PARRY! !!";

        long startMs = System.currentTimeMillis();
        boolean parried = false;

        while (true) {
            long elapsed = System.currentTimeMillis() - startMs;
            if (elapsed >= sweepMs) {
                break;
            }
            double cursor = (double) elapsed / sweepMs;
            visual.setParryWindow(true, cursor, targetCenter, yellowHalf, prompt);
            renderFrame();

            InputAction polled = inputHandler.pollNextAction();
            if (polled == InputAction.TIMED_ACTION || polled == InputAction.CONFIRM) {
                parried = Math.abs(cursor - targetCenter) <= yellowHalf;
                break;
            }
            sleepQuietly(20L);
        }

        visual.setParryWindow(false, 0.0, targetCenter, yellowHalf, null);
        return parried;
    }

    private void animatePlayerAttack(
        CombatAction action,
        CombatEngine.PlayerPhaseOutcome outcome,
        TimingResult timing,
        boolean enemyParried
    ) throws IOException {
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        boolean isFireball = action.getAbilityId() != null
            && !java.util.Set.of("power_strike", "quick_strike", "shield").contains(action.getAbilityId());
        com.adaptiverpg.renderer.Element element = com.adaptiverpg.renderer.Element.of(
            action.getAbilityId(), engine.getPlayer().getEquippedWeapon().getId());
        visual.setElement(element);
        boolean ascii = engine.getRenderMode() == RenderMode.PLAIN_ASCII;
        String fxText = isFireball
            ? (ascii ? "((***" + element.label + "***))" : "(( " + element.label + " ))")
            : (ascii ? ">>> SLASH! >>>" : "\uF0E7 >>> SLASH! >>> \uF0E7");
        TextColor fxColor = isFireball ? ColorPalette.DANGER : timing.color();

        if (isFireball) {
            engine.getSoundManager().playFireball();
        } else {
            engine.getSoundManager().playSlash(outcome.criticalHit());
        }

        if (!ascii) {
            // Dash in for melee, then strike.
            for (int step = 1; step <= 5 && !isFireball; step++) {
                visual.setHeroOffsetX(step * 3);
                renderFrame();
                sleepQuietly(28L);
            }
            String label = enemyParried ? "PARRIED!" : timing.label() + (outcome.criticalHit() ? " CRIT!" : "");
            String popup = label + " -" + outcome.damageDealt();
            TextColor popupColor = enemyParried ? ColorPalette.BORDER : timing.color();
            if (!isFireball) {
                visual.setEnemyPopup(popup, popupColor);
            }
            if (!isFireball) {
                visual.setEnemyFlash(ColorPalette.FG_DEFAULT);
            }
            CombatFx.Kind kind = isFireball ? CombatFx.Kind.FIREBALL
                : enemyParried ? CombatFx.Kind.PARRY : CombatFx.Kind.SLASH;
            if (isFireball) {
                playFireballFlight();
                visual.setEnemyPopup(popup, popupColor);
            }
            playFx(kind, true, outcome.criticalHit() && !enemyParried);
            visual.setHeroOffsetX(0);
            renderFrame();
            sleepQuietly(320L);
            visual.setEnemyPopup(null, null);
            return;
        }

        for (int step = 0; step <= 5; step++) {
            double progress = step / 5.0;
            visual.setHeroOffsetX(step <= 3 ? step * 2 : (5 - step) * 2);
            visual.setProjectile(fxText, progress, fxColor);
            if (step >= 4) {
                visual.setEnemyFlash(enemyParried ? ColorPalette.BORDER : (step == 4 ? ColorPalette.FG_DEFAULT : ColorPalette.DANGER));
                String prefix = enemyParried ? "PARRIED! " : (timing.label() + " ");
                visual.setEnemyPopup(
                    prefix + "-" + outcome.damageDealt() + (outcome.criticalHit() ? " CRIT!" : ""),
                    enemyParried ? ColorPalette.BORDER : timing.color()
                );
            }
            renderFrame();
            sleepQuietly(42L);
        }
        visual.clearProjectile();
        visual.setEnemyFlash(null);
        visual.setHeroOffsetX(0);
        renderFrame();
        sleepQuietly(110L);
    }

    private void animateEnemyAttack(CombatResult result, boolean parried, boolean enemyPerfect) throws IOException {
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        if (result.getEnemyIntent() != null && result.getEnemyIntent().isDefensive()) {
            engine.getSoundManager().playShield();
            visual.setEnemyPopup("GUARD UP!", ColorPalette.HIGHLIGHT);
            renderFrame();
            sleepQuietly(220L);
            return;
        }

        if (parried) {
            engine.getSoundManager().playParry();
        } else {
            engine.getSoundManager().playEnemyHit();
        }

        if (engine.getRenderMode() != RenderMode.PLAIN_ASCII) {
            for (int step = 1; step <= 5; step++) {
                visual.setEnemyOffsetX(-step * 3);
                renderFrame();
                sleepQuietly(28L);
            }
            String popup = (parried ? "PARRIED!" : enemyPerfect ? "ENEMY PERFECT!"
                : result.isDefenseSucceeded() ? "BLOCKED" : "HIT!") + " -" + result.getDamageReceivedByPlayer();
            visual.setHeroPopup(popup, parried ? ColorPalette.BORDER : ColorPalette.DANGER);
            visual.setHeroFlash(parried ? ColorPalette.BORDER : ColorPalette.DANGER);
            playFx(parried ? CombatFx.Kind.PARRY : CombatFx.Kind.CLAW, false, false);
            visual.setEnemyOffsetX(0);
            renderFrame();
            sleepQuietly(140L);
            return;
        }

        for (int step = 0; step <= 4; step++) {
            visual.setEnemyOffsetX(step <= 2 ? -step * 2 : -(4 - step) * 2);
            if (step >= 2) {
                visual.setHeroFlash(parried ? ColorPalette.BORDER : ColorPalette.DANGER);
                String popup;
                if (parried) {
                    popup = "PARRIED! -" + result.getDamageReceivedByPlayer();
                } else if (enemyPerfect) {
                    popup = "ENEMY PERFECT! -" + result.getDamageReceivedByPlayer();
                } else {
                    popup = "-" + result.getDamageReceivedByPlayer() + (result.isDefenseSucceeded() ? " (BLOCKED)" : "");
                }
                visual.setHeroPopup(popup, parried ? ColorPalette.BORDER : (enemyPerfect ? ColorPalette.ARCANE : ColorPalette.DANGER));
            }
            renderFrame();
            sleepQuietly(45L);
        }
        visual.setHeroFlash(null);
        visual.setEnemyOffsetX(0);
        renderFrame();
        sleepQuietly(110L);
    }

    private void drainInputQueue() throws IOException {
        while (inputHandler.pollNextAction() != InputAction.NONE) {
            // Drain stray buffered keystrokes before timing mini-game.
        }
    }

    private MusicPlayer.Track currentTrack() {
        return switch (engine.getState()) {
            case MAIN_MENU -> MusicPlayer.Track.MENU;
            case EXPLORATION, INVENTORY -> switch (engine.getWorldMap().getTheme() % 3) {
                case 1 -> MusicPlayer.Track.ICE;
                case 2 -> MusicPlayer.Track.VOLCANO;
                default -> MusicPlayer.Track.DESERT;
            };
            case COMBAT -> !engine.getActiveEnemy().isBoss() ? MusicPlayer.Track.BATTLE
                : switch (engine.getWorldMap().getTheme() % 3) {
                    case 1 -> MusicPlayer.Track.BOSS_ICE;
                    case 2 -> MusicPlayer.Track.BOSS_VOLCANO;
                    default -> MusicPlayer.Track.BOSS_DESERT;
                };
            case VICTORY, GAME_OVER -> null; // let the jingle play alone
        };
    }

    private void renderFrame() throws IOException {
        music.play(currentTrack());
        engine.renderToBuffer(renderer.getBuffer());
        renderer.render();
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
