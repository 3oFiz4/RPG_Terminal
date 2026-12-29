package com.adaptiverpg;

import com.adaptiverpg.engine.GameConfig;
import com.adaptiverpg.engine.GameEngine;
import com.adaptiverpg.engine.GameLoop;
import com.adaptiverpg.input.InputHandler;
import com.adaptiverpg.renderer.RenderMode;
import com.adaptiverpg.renderer.TerminalRenderer;

import java.io.IOException;

/**
 * Application entry point. Parses optional CLI flags and delegates to GameLoop.
 */
public final class Main {

    private Main() {}

    public static void main(String[] args) {
        GameConfig config = parseArgs(args);
        boolean forceGui = hasFlag(args, "--gui");
        try (TerminalRenderer renderer = new TerminalRenderer(forceGui)) {
            GameEngine engine = new GameEngine(config);
            InputHandler inputHandler = new InputHandler(renderer);
            GameLoop loop = new GameLoop(engine, renderer, inputHandler);
            loop.run();
        } catch (IOException e) {
            System.err.println("Terminal error: " + e.getMessage());
            System.exit(1);
        }
    }

    private static boolean hasFlag(String[] args, String flag) {
        if (args == null) {
            return false;
        }
        for (String arg : args) {
            if (flag.equalsIgnoreCase(arg)) {
                return true;
            }
        }
        return false;
    }

    private static GameConfig parseArgs(String[] args) {
        GameConfig.Builder builder = new GameConfig.Builder()
            .soundEnabled(true)
            .promptPlayerName(true);
        if (args == null) {
            return builder.build();
        }
        for (String arg : args) {
            if ("--ascii".equalsIgnoreCase(arg)) {
                builder.initialRenderMode(RenderMode.PLAIN_ASCII);
            } else if ("--half-block".equalsIgnoreCase(arg)) {
                builder.initialRenderMode(RenderMode.HALF_BLOCKS);
            } else if ("--fixed-easy".equalsIgnoreCase(arg)) {
                builder.difficultyMode(GameConfig.DifficultyMode.FIXED_EASY);
            } else if ("--fixed-normal".equalsIgnoreCase(arg)) {
                builder.difficultyMode(GameConfig.DifficultyMode.FIXED_NORMAL);
            } else if ("--fixed-hard".equalsIgnoreCase(arg)) {
                builder.difficultyMode(GameConfig.DifficultyMode.FIXED_HARD);
            } else if ("--fixed-extreme".equalsIgnoreCase(arg)) {
                builder.difficultyMode(GameConfig.DifficultyMode.FIXED_EXTREME);
            } else if ("--fixed-apollyon".equalsIgnoreCase(arg)) {
                builder.difficultyMode(GameConfig.DifficultyMode.FIXED_APOLLYON);
            } else if ("--mute".equalsIgnoreCase(arg)) {
                builder.soundEnabled(false);
            }
        }
        return builder.build();
    }
}
