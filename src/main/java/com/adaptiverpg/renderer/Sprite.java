package com.adaptiverpg.renderer;

import com.googlecode.lanterna.TextColor;

import java.util.Objects;

/**
 * Immutable 2D character-based pixel art sprite.
 * Supports transparent cells and symbol-to-color mapping.
 */
public final class Sprite {

    public static final char DEFAULT_TRANSPARENT = ' ';

    private final String id;
    private final char[][] cells;
    private final int width;
    private final int height;
    private final char transparentChar;
    private final ColorPalette palette;

    public Sprite(String id, String[] rows, ColorPalette palette) {
        this(id, rows, palette, DEFAULT_TRANSPARENT);
    }

    public Sprite(String id, String[] rows, ColorPalette palette, char transparentChar) {
        this.id = Objects.requireNonNull(id, "Sprite id must not be null");
        this.palette = Objects.requireNonNull(palette, "ColorPalette must not be null");
        this.transparentChar = transparentChar;
        if (rows == null || rows.length == 0) {
            throw new IllegalArgumentException("Sprite must have at least one row");
        }
        int maxCols = 0;
        for (String row : rows) {
            if (row != null && row.length() > maxCols) {
                maxCols = row.length();
            }
        }
        if (maxCols == 0) {
            throw new IllegalArgumentException("Sprite must have non-zero width");
        }
        this.height = rows.length;
        this.width = maxCols;
        this.cells = new char[height][width];
        for (int r = 0; r < height; r++) {
            String row = rows[r] == null ? "" : rows[r];
            for (int c = 0; c < width; c++) {
                this.cells[r][c] = c < row.length() ? row.charAt(c) : transparentChar;
            }
        }
    }

    public String getId() {
        return id;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public char getSymbolAt(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return transparentChar;
        }
        return cells[y][x];
    }

    public boolean isTransparent(int x, int y) {
        char symbol = getSymbolAt(x, y);
        return symbol == transparentChar || symbol == '.';
    }

    public TextColor getColorAt(int x, int y) {
        return palette.colorFor(getSymbolAt(x, y));
    }

    public ColorPalette getPalette() {
        return palette;
    }
}
