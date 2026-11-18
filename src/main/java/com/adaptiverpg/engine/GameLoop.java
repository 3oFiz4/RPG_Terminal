package com.adaptiverpg.engine;

import com.adaptiverpg.input.InputAction;
import com.adaptiverpg.input.InputHandler;
import com.adaptiverpg.renderer.TerminalRenderer;

import java.io.IOException;
import java.util.Objects;

/**
 * Predictable event-driven turn-based game loop.
 * Redraws only when state changes or the terminal is resized—never busy-loops.
 */
public final class GameLoop {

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
                    engine.renderToBuffer(renderer.getBuffer());
                    renderer.render();
                    engine.clearDirty();
                }
                InputAction action = inputHandler.readNextAction();
                engine.handleInput(action);
            }
        } finally {
            renderer.close();
        }
    }
}
