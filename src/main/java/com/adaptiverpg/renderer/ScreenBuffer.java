package com.adaptiverpg.renderer;

import com.googlecode.lanterna.TextColor;

import java.util.Arrays;
import java.util.Objects;

/**
 * Double-buffered 2D terminal cell grid with diff tracking and safe bounds clipping.
 * Independent of game logic and Lanterna's concrete terminal backend.
 */
public final class ScreenBuffer {

    public static final class Cell {
        private final char character;
        private final TextColor foreground;
        private final TextColor background;

        public Cell(char character, TextColor foreground, TextColor background) {
            this.character = character;
            this.foreground = Objects.requireNonNull(foreground);
            this.background = Objects.requireNonNull(background);
        }

        public char getCharacter() {
            return character;
        }

        public TextColor getForeground() {
            return foreground;
        }

        public TextColor getBackground() {
            return background;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof Cell other)) {
                return false;
            }
            return character == other.character
                && foreground.equals(other.foreground)
                && background.equals(other.background);
        }

        @Override
        public int hashCode() {
            return Objects.hash(character, foreground, background);
        }
    }

    public static final Cell EMPTY_CELL = new Cell(' ', ColorPalette.FG_DEFAULT, ColorPalette.BG_DEFAULT);

    private int width;
    private int height;
    private Cell[][] currentFrame;
    private Cell[][] previousFrame;
    private boolean fullRedrawRequired;

    public ScreenBuffer(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Buffer dimensions must be positive: " + width + "x" + height);
        }
        this.width = width;
        this.height = height;
        this.currentFrame = allocateGrid(width, height);
        this.previousFrame = allocateGrid(width, height);
        this.fullRedrawRequired = true;
    }

    private static Cell[][] allocateGrid(int width, int height) {
        Cell[][] grid = new Cell[height][width];
        for (int y = 0; y < height; y++) {
            Arrays.fill(grid[y], EMPTY_CELL);
        }
        return grid;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public void resize(int newWidth, int newHeight) {
        if (newWidth <= 0 || newHeight <= 0) {
            return;
        }
        if (newWidth == this.width && newHeight == this.height) {
            return;
        }
        this.width = newWidth;
        this.height = newHeight;
        this.currentFrame = allocateGrid(newWidth, newHeight);
        this.previousFrame = allocateGrid(newWidth, newHeight);
        this.fullRedrawRequired = true;
    }

    public void clear() {
        clear(ColorPalette.BG_DEFAULT);
    }

    public void clear(TextColor bgColor) {
        Cell fill = bgColor.equals(ColorPalette.BG_DEFAULT)
            ? EMPTY_CELL
            : new Cell(' ', ColorPalette.FG_DEFAULT, bgColor);
        for (int y = 0; y < height; y++) {
            Arrays.fill(currentFrame[y], fill);
        }
    }

    public boolean inBounds(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    public void setCell(int x, int y, char ch, TextColor fg, TextColor bg) {
        if (!inBounds(x, y)) {
            return;
        }
        currentFrame[y][x] = new Cell(ch, fg, bg);
    }

    public Cell getCell(int x, int y) {
        if (!inBounds(x, y)) {
            return EMPTY_CELL;
        }
        return currentFrame[y][x];
    }

    public boolean isCellDirty(int x, int y) {
        if (!inBounds(x, y)) {
            return false;
        }
        return fullRedrawRequired || !currentFrame[y][x].equals(previousFrame[y][x]);
    }

    public int countDirtyCells() {
        int dirty = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (isCellDirty(x, y)) {
                    dirty++;
                }
            }
        }
        return dirty;
    }

    public boolean isFullRedrawRequired() {
        return fullRedrawRequired;
    }

    /**
     * Copies currentFrame into previousFrame after flushing to the terminal.
     */
    public void commitFrame() {
        for (int y = 0; y < height; y++) {
            System.arraycopy(currentFrame[y], 0, previousFrame[y], 0, width);
        }
        this.fullRedrawRequired = false;
    }

    public void drawText(int x, int y, String text, TextColor fg, TextColor bg) {
        if (text == null || y < 0 || y >= height) {
            return;
        }
        for (int i = 0; i < text.length(); i++) {
            int cx = x + i;
            if (cx >= width) {
                break;
            }
            if (cx >= 0) {
                setCell(cx, y, text.charAt(i), fg, bg);
            }
        }
    }

    public void drawTextCentered(int y, String text, TextColor fg, TextColor bg) {
        if (text == null) {
            return;
        }
        int x = Math.max(1, (width - text.length()) / 2);
        drawText(x, y, text, fg, bg);
    }

    public void drawPill(int x, int y, String text, TextColor fg, TextColor pillBg, RenderMode mode) {
        if (text == null) {
            return;
        }
        if (mode == RenderMode.PLAIN_ASCII) {
            drawText(x, y, "[" + text + "]", pillBg, ColorPalette.BG_DEFAULT);
            return;
        }
        setCell(x, y, '\uE0B6', pillBg, ColorPalette.BG_DEFAULT);
        drawText(x + 1, y, text, fg, pillBg);
        setCell(x + 1 + text.length(), y, '\uE0B4', pillBg, ColorPalette.BG_DEFAULT);
    }

    public void fillRect(int x, int y, int rectWidth, int rectHeight, char ch, TextColor fg, TextColor bg) {
        for (int ry = y; ry < y + rectHeight; ry++) {
            for (int rx = x; rx < x + rectWidth; rx++) {
                setCell(rx, ry, ch, fg, bg);
            }
        }
    }

    public void drawStyledBox(int x, int y, int boxWidth, int boxHeight, String title, TextColor borderColor, RenderMode mode) {
        if (mode == RenderMode.PLAIN_ASCII) {
            drawBox(x, y, boxWidth, boxHeight, title, borderColor);
            return;
        }
        if (boxWidth < 2 || boxHeight < 2) {
            return;
        }
        for (int bx = x; bx < x + boxWidth; bx++) {
            setCell(bx, y, '\u2550', borderColor, ColorPalette.BG_DEFAULT);
            setCell(bx, y + boxHeight - 1, '\u2550', borderColor, ColorPalette.BG_DEFAULT);
        }
        for (int by = y; by < y + boxHeight; by++) {
            setCell(x, by, '\u2551', borderColor, ColorPalette.BG_DEFAULT);
            setCell(x + boxWidth - 1, by, '\u2551', borderColor, ColorPalette.BG_DEFAULT);
        }
        setCell(x, y, '\u2554', borderColor, ColorPalette.BG_DEFAULT);
        setCell(x + boxWidth - 1, y, '\u2557', borderColor, ColorPalette.BG_DEFAULT);
        setCell(x, y + boxHeight - 1, '\u255A', borderColor, ColorPalette.BG_DEFAULT);
        setCell(x + boxWidth - 1, y + boxHeight - 1, '\u255D', borderColor, ColorPalette.BG_DEFAULT);

        if (title != null && !title.isEmpty() && boxWidth > 4) {
            String clipped = title.length() > boxWidth - 4 ? title.substring(0, boxWidth - 4) : title;
            drawText(x + 2, y, " " + clipped + " ", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        }
    }

    public void drawBox(int x, int y, int boxWidth, int boxHeight, String title, TextColor borderColor) {
        if (boxWidth < 2 || boxHeight < 2) {
            return;
        }
        for (int bx = x; bx < x + boxWidth; bx++) {
            setCell(bx, y, '-', borderColor, ColorPalette.BG_DEFAULT);
            setCell(bx, y + boxHeight - 1, '-', borderColor, ColorPalette.BG_DEFAULT);
        }
        for (int by = y; by < y + boxHeight; by++) {
            setCell(x, by, '|', borderColor, ColorPalette.BG_DEFAULT);
            setCell(x + boxWidth - 1, by, '|', borderColor, ColorPalette.BG_DEFAULT);
        }
        setCell(x, y, '+', borderColor, ColorPalette.BG_DEFAULT);
        setCell(x + boxWidth - 1, y, '+', borderColor, ColorPalette.BG_DEFAULT);
        setCell(x, y + boxHeight - 1, '+', borderColor, ColorPalette.BG_DEFAULT);
        setCell(x + boxWidth - 1, y + boxHeight - 1, '+', borderColor, ColorPalette.BG_DEFAULT);

        if (title != null && !title.isEmpty() && boxWidth > 4) {
            String clipped = title.length() > boxWidth - 4 ? title.substring(0, boxWidth - 4) : title;
            drawText(x + 2, y, " " + clipped + " ", ColorPalette.HIGHLIGHT, ColorPalette.BG_DEFAULT);
        }
    }

    public void drawBar(int x, int y, int barWidth, int current, int max, TextColor fillColor, RenderMode mode) {
        if (barWidth <= 0) {
            return;
        }
        int safeMax = Math.max(1, max);
        int clamped = Math.max(0, Math.min(current, safeMax));
        int filled = (int) Math.round(((double) clamped / safeMax) * barWidth);

        for (int i = 0; i < barWidth; i++) {
            boolean isFilled = i < filled;
            if (mode == RenderMode.PLAIN_ASCII) {
                char ch = isFilled ? '#' : '-';
                setCell(x + i, y, ch, isFilled ? fillColor : ColorPalette.MUTED, ColorPalette.BG_DEFAULT);
            } else {
                TextColor bg = isFilled ? fillColor : ColorPalette.BAR_EMPTY;
                setCell(x + i, y, ' ', ColorPalette.FG_DEFAULT, bg);
            }
        }
    }

    /**
     * Renders a sprite at (originX, originY) using the specified rendering mode.
     * Transparent cells leave the underlying buffer intact.
     */
    public void drawSprite(int originX, int originY, Sprite sprite, RenderMode mode) {
        drawSprite(originX, originY, sprite, mode, null);
    }

    public void drawSprite(int originX, int originY, Sprite sprite, RenderMode mode, TextColor flashOverride) {
        Objects.requireNonNull(sprite);
        Objects.requireNonNull(mode);

        switch (mode) {
            case COLORED_BLOCKS -> drawSpriteColoredBlocks(originX, originY, sprite, flashOverride);
            case HALF_BLOCKS -> drawSpriteHalfBlocks(originX, originY, sprite, flashOverride);
            case PLAIN_ASCII -> drawSpriteAscii(originX, originY, sprite, flashOverride);
        }
    }

    private void drawSpriteColoredBlocks(int originX, int originY, Sprite sprite, TextColor flashOverride) {
        for (int sy = 0; sy < sprite.getHeight(); sy++) {
            for (int sx = 0; sx < sprite.getWidth(); sx++) {
                if (sprite.isTransparent(sx, sy)) {
                    continue;
                }
                TextColor color = flashOverride != null ? flashOverride : sprite.getColorAt(sx, sy);
                int tx = originX + (sx * 2);
                int ty = originY + sy;
                setCell(tx, ty, ' ', ColorPalette.FG_DEFAULT, color);
                setCell(tx + 1, ty, ' ', ColorPalette.FG_DEFAULT, color);
            }
        }
    }

    private void drawSpriteHalfBlocks(int originX, int originY, Sprite sprite, TextColor flashOverride) {
        // Pack two vertical sprite rows into a single terminal row using upper half-block (▀).
        for (int sy = 0; sy < sprite.getHeight(); sy += 2) {
            int ty = originY + (sy / 2);
            for (int sx = 0; sx < sprite.getWidth(); sx++) {
                boolean topTransparent = sprite.isTransparent(sx, sy);
                boolean botTransparent = (sy + 1 >= sprite.getHeight()) || sprite.isTransparent(sx, sy + 1);
                if (topTransparent && botTransparent) {
                    continue;
                }
                int tx = originX + sx;
                Cell existing = getCell(tx, ty);
                TextColor topColor = topTransparent
                    ? existing.getBackground()
                    : (flashOverride != null ? flashOverride : sprite.getColorAt(sx, sy));
                TextColor botColor = botTransparent
                    ? existing.getBackground()
                    : (flashOverride != null ? flashOverride : sprite.getColorAt(sx, sy + 1));
                setCell(tx, ty, '\u2580', topColor, botColor);
            }
        }
    }

    private void drawSpriteAscii(int originX, int originY, Sprite sprite, TextColor flashOverride) {
        for (int sy = 0; sy < sprite.getHeight(); sy++) {
            for (int sx = 0; sx < sprite.getWidth(); sx++) {
                if (sprite.isTransparent(sx, sy)) {
                    continue;
                }
                char ch = sprite.getSymbolAt(sx, sy);
                TextColor fg = flashOverride != null ? flashOverride : sprite.getColorAt(sx, sy);
                setCell(originX + sx, originY + sy, ch, fg, ColorPalette.BG_DEFAULT);
            }
        }
    }
}
