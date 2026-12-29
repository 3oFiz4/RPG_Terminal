package com.adaptiverpg.renderer;

import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.TextCharacter;
import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.screen.Screen;
import com.googlecode.lanterna.screen.TerminalScreen;
import com.googlecode.lanterna.terminal.DefaultTerminalFactory;
import com.googlecode.lanterna.terminal.Terminal;
import com.googlecode.lanterna.terminal.swing.SwingTerminalFontConfiguration;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Manages the Lanterna terminal and screen lifecycle with buffered delta rendering.
 * Guarantees safe terminal state restoration on normal exit, exceptions, or JVM shutdown.
 */
public final class TerminalRenderer implements AutoCloseable {

    private final Terminal terminal;
    private final boolean ownsTerminal;
    private Screen screen;
    private ScreenBuffer buffer;
    private boolean initialized;
    private boolean closed;
    private Thread shutdownHook;

    public TerminalRenderer() throws IOException {
        this(createDefaultTerminal(false), true);
    }

    public TerminalRenderer(boolean forceGuiWindow) throws IOException {
        this(createDefaultTerminal(forceGuiWindow), true);
    }

    /**
     * Constructor allowing injection of a virtual or mock terminal for headless testing.
     */
    public TerminalRenderer(Terminal terminal) {
        this(Objects.requireNonNull(terminal, "Terminal must not be null"), false);
    }

    private TerminalRenderer(Terminal terminal, boolean ownsTerminal) {
        this.terminal = terminal;
        this.ownsTerminal = ownsTerminal;
    }

    private static final int DEFAULT_COLS = 148;
    private static final int DEFAULT_ROWS = 42;
    private static final int FONT_SIZE_PT = 15;

    private static Terminal createDefaultTerminal(boolean forceGuiWindow) throws IOException {
        DefaultTerminalFactory factory = new DefaultTerminalFactory()
            .setMouseCaptureMode(com.googlecode.lanterna.terminal.MouseCaptureMode.CLICK_RELEASE)
            .setInitialTerminalSize(new TerminalSize(DEFAULT_COLS, DEFAULT_ROWS))
            .setTerminalEmulatorTitle("Adaptive Terminal RPG — Mythic Labyrinth");
        if (!GraphicsEnvironment.isHeadless()) {
            factory.setTerminalEmulatorFontConfiguration(buildFontConfiguration());
            if (forceGuiWindow) {
                return factory.createTerminalEmulator();
            }
        }
        try {
            return factory.createTerminal();
        } catch (IOException e) {
            if (!GraphicsEnvironment.isHeadless()) {
                return factory.createTerminalEmulator();
            }
            throw e;
        }
    }

    private static SwingTerminalFontConfiguration buildFontConfiguration() {
        Set<String> available = new HashSet<>(Arrays.asList(
            GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()
        ));
        String[] preferred = {
            "JetBrainsMono NFM Thin",
            "JetBrainsMonoNL NFM Thin",
            "JetBrainsMono NFM",
            "JetBrainsMono NF Thin",
            "JetBrainsMono Nerd Font Mono Thin",
            "JetBrainsMono NF",
            "JetBrainsMono Nerd Font",
            "JetBrains Mono",
            "Consolas",
            Font.MONOSPACED
        };
        String chosen = Font.MONOSPACED;
        for (String name : preferred) {
            if (available.contains(name)) {
                chosen = name;
                break;
            }
        }
        Font primary = new Font(chosen, Font.PLAIN, FONT_SIZE_PT);
        Font fallback = new Font(Font.MONOSPACED, Font.PLAIN, FONT_SIZE_PT);
        return SwingTerminalFontConfiguration.newInstance(primary, fallback);
    }

    public synchronized void initialize() throws IOException {
        if (initialized) {
            return;
        }
        this.screen = new TerminalScreen(terminal);
        this.screen.startScreen();
        this.screen.setCursorPosition(null);
        TerminalSize size = this.screen.getTerminalSize();
        this.buffer = new ScreenBuffer(Math.max(1, size.getColumns()), Math.max(1, size.getRows()));
        this.initialized = true;
        this.closed = false;

        if (ownsTerminal) {
            this.shutdownHook = new Thread(this::closeQuietly, "terminal-restore-hook");
            Runtime.getRuntime().addShutdownHook(this.shutdownHook);
        }
    }

    public ScreenBuffer getBuffer() {
        ensureInitialized();
        return buffer;
    }

    public TerminalSize getTerminalSize() {
        ensureInitialized();
        return screen.getTerminalSize();
    }

    /**
     * Checks whether the terminal was resized and updates the screen buffer accordingly.
     *
     * @return true if a resize occurred and callers should re-render the current view.
     */
    public boolean handleResizeIfNeeded() {
        ensureInitialized();
        TerminalSize newSize = screen.doResizeIfNecessary();
        if (newSize != null) {
            buffer.resize(Math.max(1, newSize.getColumns()), Math.max(1, newSize.getRows()));
            return true;
        }
        return false;
    }

    /**
     * Flushes only changed cells from the ScreenBuffer into Lanterna's screen
     * and performs a delta refresh to prevent flicker and unnecessary redraws.
     *
     * @return number of terminal cells updated in this frame.
     */
    public int render() throws IOException {
        ensureInitialized();
        boolean fullRedraw = buffer.isFullRedrawRequired();
        int updatedCells = 0;

        for (int y = 0; y < buffer.getHeight(); y++) {
            for (int x = 0; x < buffer.getWidth(); x++) {
                if (buffer.isCellDirty(x, y)) {
                    ScreenBuffer.Cell cell = buffer.getCell(x, y);
                    TextCharacter tc = TextCharacter.fromCharacter(
                        cell.getCharacter(),
                        cell.getForeground(),
                        cell.getBackground()
                    )[0];
                    screen.setCharacter(x, y, tc);
                    updatedCells++;
                }
            }
        }

        if (updatedCells > 0 || fullRedraw) {
            screen.refresh(fullRedraw ? Screen.RefreshType.COMPLETE : Screen.RefreshType.DELTA);
            buffer.commitFrame();
        }
        return updatedCells;
    }

    public KeyStroke readInput() throws IOException {
        ensureInitialized();
        return screen.readInput();
    }

    public KeyStroke pollInput() throws IOException {
        ensureInitialized();
        return screen.pollInput();
    }

    public boolean isInitialized() {
        return initialized && !closed;
    }

    private void ensureInitialized() {
        if (!initialized || closed) {
            throw new IllegalStateException("TerminalRenderer is not initialized or already closed.");
        }
    }

    private void closeQuietly() {
        try {
            close();
        } catch (IOException ignored) {
            // Best-effort restoration during JVM shutdown.
        }
    }

    @Override
    public synchronized void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        IOException firstError = null;
        if (screen != null) {
            try {
                screen.stopScreen();
            } catch (IOException e) {
                firstError = e;
            }
            try {
                screen.close();
            } catch (IOException e) {
                if (firstError == null) {
                    firstError = e;
                }
            }
        }
        if (ownsTerminal && terminal != null) {
            try {
                terminal.close();
            } catch (IOException e) {
                if (firstError == null) {
                    firstError = e;
                }
            }
        }
        if (shutdownHook != null) {
            try {
                Runtime.getRuntime().removeShutdownHook(shutdownHook);
            } catch (IllegalStateException ignored) {
                // JVM is already shutting down.
            }
            shutdownHook = null;
        }
        if (firstError != null) {
            throw firstError;
        }
    }
}
