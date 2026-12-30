package com.adaptiverpg.input;

import com.adaptiverpg.renderer.TerminalRenderer;
import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.input.KeyType;

import java.io.IOException;
import java.util.Objects;

/**
 * Translates Lanterna KeyStrokes into semantic InputActions.
 */
public final class InputHandler {

    private final TerminalRenderer renderer;

    public InputHandler(TerminalRenderer renderer) {
        this.renderer = Objects.requireNonNull(renderer, "TerminalRenderer must not be null");
    }

    private java.util.function.BiFunction<Integer, Integer, InputAction> clicks = (col, row) -> InputAction.NONE;

    public void onClick(java.util.function.BiFunction<Integer, Integer, InputAction> resolver) {
        this.clicks = Objects.requireNonNull(resolver);
    }

    private InputAction resolve(KeyStroke key) {
        if (key instanceof com.googlecode.lanterna.input.MouseAction mouse) {
            if (mouse.getActionType() == com.googlecode.lanterna.input.MouseActionType.SCROLL_UP) {
                return InputAction.SCROLL_UP;
            }
            if (mouse.getActionType() == com.googlecode.lanterna.input.MouseActionType.SCROLL_DOWN) {
                return InputAction.SCROLL_DOWN;
            }
            return mouse.getActionType() == com.googlecode.lanterna.input.MouseActionType.CLICK_DOWN
                ? clicks.apply(mouse.getPosition().getColumn(), mouse.getPosition().getRow())
                : InputAction.NONE;
        }
        return translate(key);
    }

    public InputAction readNextAction() throws IOException {
        KeyStroke key = renderer.readInput();
        return resolve(key);
    }

    public InputAction pollNextAction() throws IOException {
        KeyStroke key = renderer.pollInput();
        return resolve(key);
    }

    public KeyStroke pollRawKey() throws IOException {
        return renderer.pollInput();
    }

    public static InputAction translate(KeyStroke key) {
        if (key == null) {
            return InputAction.NONE;
        }
        KeyType type = key.getKeyType();
        if (type == KeyType.EOF) {
            return InputAction.QUIT;
        }
        if (type == KeyType.Escape) {
            return InputAction.CANCEL;
        }
        if (type == KeyType.Enter) {
            return InputAction.CONFIRM;
        }
        if (type == KeyType.ArrowUp) {
            return InputAction.UP;
        }
        if (type == KeyType.ArrowDown) {
            return InputAction.DOWN;
        }
        if (type == KeyType.ArrowLeft) {
            return InputAction.LEFT;
        }
        if (type == KeyType.ArrowRight) {
            return InputAction.RIGHT;
        }
        if (type == KeyType.Character && key.getCharacter() != null) {
            char ch = Character.toLowerCase(key.getCharacter());
            return switch (ch) {
                case 'w', 'k' -> InputAction.UP;
                case 's', 'j' -> InputAction.DOWN;
                case 'a', 'h' -> InputAction.LEFT;
                case 'd', 'l' -> InputAction.RIGHT;
                case '1' -> InputAction.OPTION_1;
                case '2' -> InputAction.OPTION_2;
                case '3' -> InputAction.OPTION_3;
                case '4' -> InputAction.OPTION_4;
                case '5' -> InputAction.OPTION_5;
                case '6' -> InputAction.OPTION_6;
                case '7' -> InputAction.OPTION_7;
                case '8' -> InputAction.OPTION_8;
                case '9' -> InputAction.OPTION_9;
                case ' ' -> InputAction.TIMED_ACTION;
                case 'p' -> InputAction.OPEN_SHOP;
                case 'i' -> InputAction.OPEN_INVENTORY;
                case 't' -> InputAction.OPEN_TELEMETRY;
                case 'c' -> InputAction.OPEN_CODEX;
                case 'r' -> InputAction.OPEN_LEADERBOARD;
                case ',' -> InputAction.OPEN_ADMIN;
                case 'm' -> InputAction.TOGGLE_RENDER_MODE;
                case 'f' -> InputAction.TOGGLE_DIFFICULTY_MODE;
                case 'n' -> InputAction.TOGGLE_SOUND;
                case 'v' -> InputAction.SAVE_GAME;
                case 'q' -> InputAction.QUIT;
                default -> InputAction.NONE;
            };
        }
        return InputAction.NONE;
    }
}
