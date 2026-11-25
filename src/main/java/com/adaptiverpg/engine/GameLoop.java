package com.adaptiverpg.engine;

import com.adaptiverpg.combat.CombatAction;
import com.adaptiverpg.combat.CombatEngine;
import com.adaptiverpg.combat.CombatResult;
import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.input.InputHandler;
import com.adaptiverpg.renderer.ColorPalette;
import com.adaptiverpg.renderer.TerminalRenderer;
import com.googlecode.lanterna.TextColor;

import java.io.IOException;
import java.util.Objects;

/**
 * Event-driven turn-based game loop with interactive strike timing,
 * reactive parry windows, multi-frame combat animations, and sound cues.
 */
public final class GameLoop {

    private record TimingResult(double multiplier, boolean guaranteedCrit, String label, TextColor color) {}

    private final GameEngine engine;
    private final TerminalRenderer renderer;
    private final InputHandler inputHandler;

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

        TimingResult timing = runStrikeTimingMiniGame(action);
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
            boolean parried = runParryWindow();
            finalResult = engine.executeInteractiveEnemyPhase(playerPhase, parried);
            animateEnemyAttack(finalResult, parried);
        }

        engine.getCombatVisual().reset();
        engine.finalizeInteractiveTurn(action, finalResult, reactionMs);
    }

    private TimingResult runStrikeTimingMiniGame(CombatAction action) throws IOException {
        drainInputQueue();
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        String title = "fireball".equals(action.getAbilityId())
            ? "CHANNEL FIREBALL! Press [SPACE] or [ENTER]!"
            : "STRIKE TIMING! Press [SPACE] or [ENTER]!";

        long startMs = System.currentTimeMillis();
        long maxMs = 2200L;
        double cursor = 0.0;

        while (true) {
            long elapsed = System.currentTimeMillis() - startMs;
            if (elapsed >= maxMs) {
                cursor = 0.5;
                break;
            }
            double cycle = (elapsed / 850.0) % 2.0;
            cursor = cycle <= 1.0 ? cycle : (2.0 - cycle);

            visual.setTimingBar(true, cursor, title);
            renderFrame();

            InputAction polled = inputHandler.pollNextAction();
            if (polled == InputAction.TIMED_ACTION || polled == InputAction.CONFIRM) {
                break;
            }
            if (polled == InputAction.QUIT) {
                engine.handleInput(InputAction.QUIT);
                break;
            }
            sleepQuietly(28L);
        }
        visual.setTimingBar(false, cursor, null);

        double dist = Math.abs(cursor - 0.5);
        if (dist <= 0.08) {
            return new TimingResult(1.50, true, "PERFECT!", ColorPalette.HIGHLIGHT);
        }
        if (dist <= 0.20) {
            return new TimingResult(1.25, false, "GREAT!", ColorPalette.SUCCESS);
        }
        if (dist <= 0.36) {
            return new TimingResult(1.00, false, "GOOD", ColorPalette.BORDER);
        }
        return new TimingResult(0.80, false, "GLANCING", ColorPalette.MUTED);
    }

    private boolean runParryWindow() throws IOException {
        drainInputQueue();
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        String prompt = "!! " + engine.getActiveEnemy().getName() + " lunges! Press [SPACE] to PARRY! !!";
        long startMs = System.currentTimeMillis();
        long windowMs = 680L;
        boolean parried = false;

        while (true) {
            long elapsed = System.currentTimeMillis() - startMs;
            if (elapsed >= windowMs) {
                break;
            }
            double remaining = 1.0 - ((double) elapsed / windowMs);
            visual.setParryWindow(true, remaining, prompt);
            renderFrame();

            InputAction polled = inputHandler.pollNextAction();
            if (polled == InputAction.TIMED_ACTION || polled == InputAction.CONFIRM) {
                parried = true;
                break;
            }
            sleepQuietly(26L);
        }

        visual.setParryWindow(false, 0.0, null);
        return parried;
    }

    private void animatePlayerAttack(
        CombatAction action,
        CombatEngine.PlayerPhaseOutcome outcome,
        TimingResult timing
    ) throws IOException {
        GameEngine.CombatVisualState visual = engine.getCombatVisual();
        boolean isFireball = "fireball".equals(action.getAbilityId());
        boolean ascii = engine.getRenderMode() == com.adaptiverpg.renderer.RenderMode.PLAIN_ASCII;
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
