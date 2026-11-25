package com.adaptiverpg.engine;

import com.adaptiverpg.analytics.DifficultyProfile;
import com.adaptiverpg.combat.CombatAction;
import com.adaptiverpg.combat.CombatEngine;
import com.adaptiverpg.combat.CombatResult;
import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.input.InputHandler;
import com.adaptiverpg.renderer.ColorPalette;
import com.adaptiverpg.renderer.RenderMode;
import com.adaptiverpg.renderer.TerminalRenderer;
import com.googlecode.lanterna.TextColor;

import java.io.IOException;
import java.util.Objects;
import java.util.Random;

/**
 * Event-driven turn-based game loop with Bayesian-scaled multi-stage strike sliders,
 * reactive parry sliders, multi-frame combat animations, and sound cues.
 */
public final class GameLoop {

    private record TimingResult(double multiplier, boolean guaranteedCrit, String label, TextColor color) {}

    private final GameEngine engine;
    private final TerminalRenderer renderer;
    private final InputHandler inputHandler;
    private final Random random = new Random();

    public GameLoop(GameEngine engine, TerminalRenderer renderer, InputHandler inputHandler) {
        this.engine = Objects.requireNonNull(engine);
        this.renderer = Objects.requireNonNull(renderer);
        this.inputHandler = Objects.requireNonNull(inputHandler);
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
                InputAction action = inputHandler.readNextAction();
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
                engine.handleInput(action);
            }
        } finally {
            renderer.close();
        }
    }

    private void runInteractiveCombatTurn(CombatAction action) throws IOException {
        long reactionMs = engine.consumeCombatReactionMs();
        int levelBefore = engine.getPlayer().getLevel();
        engine.closeCombatSubMenu();

        DifficultyProfile profile = engine.getDifficultyController().getCurrentProfile();
        TimingResult timing = runStrikeTimingMiniGame(action, profile);
        CombatEngine.PlayerPhaseOutcome playerPhase = engine.executeInteractivePlayerPhase(
            action,
            timing.multiplier(),
            timing.guaranteedCrit()
        );

        animatePlayerAttack(action, playerPhase, timing);

        CombatResult finalResult;
        if (playerPhase.isEncounterEnded()) {
            finalResult = playerPhase.terminalResult();
            if (engine.getPlayer().getLevel() > levelBefore) {
                engine.getSoundManager().playLevelUp();
                engine.pushLog("LEVEL UP! Hero reached Lv." + engine.getPlayer().getLevel() + "! HP & MP restored!");
            }
        } else {
            boolean parried = runParryWindow(profile);
            finalResult = engine.executeInteractiveEnemyPhase(playerPhase, parried);
            animateEnemyAttack(finalResult, parried);
        }

        engine.getCombatVisual().reset();
        engine.finalizeInteractiveTurn(action, finalResult, reactionMs);
    }

    private TimingResult runStrikeTimingMiniGame(CombatAction action, DifficultyProfile profile) throws IOException {
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        int totalStages = profile.getAttackSliderCount(action, engine.getActiveEnemy().isBoss());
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
            return new TimingResult(perfectMult, true, "PERFECT! (" + yellowHits + "/" + totalStages + ")", ColorPalette.HIGHLIGHT);
        }
        if (yellowHits > 0) {
            double ratio = (double) yellowHits / totalStages;
            double mult = 0.95 + (ratio * 0.35);
            String rank = ratio >= 0.5 ? "GREAT!" : "GOOD";
            return new TimingResult(mult, false, rank + " (" + yellowHits + "/" + totalStages + ")", ColorPalette.SUCCESS);
        }
        return new TimingResult(0.75, false, "MISS! (0/" + totalStages + ")", ColorPalette.DANGER);
    }

    private boolean runParryWindow(DifficultyProfile profile) throws IOException {
        drainInputQueue();
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        long sweepMs = profile.getParrySweepDurationMs();
        double targetCenter = 0.42 + random.nextDouble() * 0.34;
        double yellowHalf = profile.getParryYellowHalfWidth();
        String prompt = "!! " + engine.getActiveEnemy().getName() + " attacks! Hit [SPACE] on YELLOW to PARRY! !!";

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
        TimingResult timing
    ) throws IOException {
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        boolean isFireball = "fireball".equals(action.getAbilityId());
        boolean ascii = engine.getRenderMode() == RenderMode.PLAIN_ASCII;
        String fxText = isFireball
            ? (ascii ? "((***FIRE***))" : "(( \uF06D\uF06D FIREBALL \uF06D\uF06D ))")
            : (ascii ? ">>> SLASH! >>>" : "\uF0E7 >>> SLASH! >>> \uF0E7");
        TextColor fxColor = isFireball ? ColorPalette.DANGER : timing.color();

        if (isFireball) {
            engine.getSoundManager().playFireball();
        } else {
            engine.getSoundManager().playSlash(outcome.criticalHit());
        }

        for (int step = 0; step <= 5; step++) {
            double progress = step / 5.0;
            visual.setHeroOffsetX(step <= 3 ? step * 2 : (5 - step) * 2);
            visual.setProjectile(fxText, progress, fxColor);
            if (step >= 4) {
                visual.setEnemyFlash(step == 4 ? ColorPalette.FG_DEFAULT : ColorPalette.DANGER);
                visual.setEnemyPopup(
                    timing.label() + " -" + outcome.damageDealt() + (outcome.criticalHit() ? " CRIT!" : ""),
                    timing.color()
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

    private void animateEnemyAttack(CombatResult result, boolean parried) throws IOException {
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

        for (int step = 0; step <= 4; step++) {
            visual.setEnemyOffsetX(step <= 2 ? -step * 2 : -(4 - step) * 2);
            if (step >= 2) {
                visual.setHeroFlash(parried ? ColorPalette.BORDER : ColorPalette.DANGER);
                String popup = parried
                    ? "PARRIED! -" + result.getDamageReceivedByPlayer()
                    : "-" + result.getDamageReceivedByPlayer() + (result.isDefenseSucceeded() ? " (BLOCKED)" : "");
                visual.setHeroPopup(popup, parried ? ColorPalette.BORDER : ColorPalette.DANGER);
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

    private void renderFrame() throws IOException {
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
