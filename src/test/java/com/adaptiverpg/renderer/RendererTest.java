package com.adaptiverpg.renderer;

import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.TextColor;
import com.googlecode.lanterna.terminal.virtual.DefaultVirtualTerminal;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class RendererTest {

    @Test
    void bufferRejectsInvalidDimensionsAndClipsOutOfBoundsSafely() {
        assertThrows(IllegalArgumentException.class, () -> new ScreenBuffer(0, 10));
        ScreenBuffer buffer = new ScreenBuffer(20, 10);
        assertDoesNotThrow(() -> buffer.setCell(-5, -2, 'X', TextColor.ANSI.RED, TextColor.ANSI.BLACK));
        assertDoesNotThrow(() -> buffer.setCell(100, 100, 'X', TextColor.ANSI.RED, TextColor.ANSI.BLACK));
        assertEquals(ScreenBuffer.EMPTY_CELL, buffer.getCell(-1, 0));
    }

    @Test
    void spritePositioningAndTransparentCellsPreserveBackground() {
        ScreenBuffer buffer = new ScreenBuffer(30, 12);
        buffer.setCell(4, 2, '.', TextColor.ANSI.WHITE, TextColor.ANSI.BLUE);

        Sprite sprite = new Sprite("test", new String[]{" #", "##"}, ColorPalette.defaultSpritePalette());
        buffer.drawSprite(4, 2, sprite, RenderMode.PLAIN_ASCII);

        // (4, 2) was transparent in sprite, so existing background cell must remain untouched
        assertEquals('.', buffer.getCell(4, 2).getCharacter());
        assertEquals(TextColor.ANSI.BLUE, buffer.getCell(4, 2).getBackground());
        // (5, 2) had '#'
        assertEquals('#', buffer.getCell(5, 2).getCharacter());
    }

    @Test
    void frameComparisonTracksOnlyChangedCells() {
        ScreenBuffer buffer = new ScreenBuffer(10, 5);
        assertEquals(50, buffer.countDirtyCells(), "Initial frame requires full draw.");
        buffer.commitFrame();
        assertEquals(0, buffer.countDirtyCells(), "Committed frame has zero dirty cells.");

        buffer.setCell(3, 2, 'A', TextColor.ANSI.YELLOW, TextColor.ANSI.BLACK);
        assertEquals(1, buffer.countDirtyCells());
        assertTrue(buffer.isCellDirty(3, 2));
        assertFalse(buffer.isCellDirty(0, 0));
    }

    @Test
    void virtualTerminalHandlesRenderResizeAndSafeShutdown() throws IOException {
        DefaultVirtualTerminal virtualTerminal = new DefaultVirtualTerminal(new TerminalSize(80, 24));
        try (TerminalRenderer renderer = new TerminalRenderer(virtualTerminal)) {
            renderer.initialize();
            assertTrue(renderer.isInitialized());

            renderer.getBuffer().drawText(2, 2, "HELLO", TextColor.ANSI.GREEN, TextColor.ANSI.BLACK);
            int firstUpdates = renderer.render();
            assertTrue(firstUpdates > 0);

            int secondUpdates = renderer.render();
            assertEquals(0, secondUpdates, "Unchanged frame should not redraw any cells.");

            virtualTerminal.setTerminalSize(new TerminalSize(100, 30));
            assertTrue(renderer.handleResizeIfNeeded());
            assertEquals(100, renderer.getBuffer().getWidth());
            assertEquals(30, renderer.getBuffer().getHeight());
        }
    }
}
