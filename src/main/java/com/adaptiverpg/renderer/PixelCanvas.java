package com.adaptiverpg.renderer;

import com.googlecode.lanterna.TextColor;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Off-screen RGB pixel surface. Every terminal cell holds two vertically stacked
 * pixels (upper half-block), giving roughly square pixels in a normal terminal font.
 */
public final class PixelCanvas {

    private static final Map<Integer, TextColor> COLORS = new HashMap<>();

    private final int width;
    private final int height;
    private final int[] pixels;

    public PixelCanvas(int cols, int rows) {
        this.width = Math.max(1, cols);
        this.height = Math.max(1, rows * 2);
        this.pixels = new int[width * height];
    }

    public int width() { return width; }
    public int height() { return height; }

    public void clear(int rgb) {
        Arrays.fill(pixels, rgb);
    }

    public int get(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height ? pixels[y * width + x] : 0;
    }

    public void set(int x, int y, int rgb) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            pixels[y * width + x] = rgb;
        }
    }

    public void blend(int x, int y, int rgb, double alpha) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            pixels[y * width + x] = mix(pixels[y * width + x], rgb, alpha);
        }
    }

    public void rect(int x, int y, int w, int h, int rgb) {
        for (int py = y; py < y + h; py++) {
            for (int px = x; px < x + w; px++) {
                set(px, py, rgb);
            }
        }
    }

    /** Soft additive-looking radial light. */
    public void glow(int cx, int cy, int radius, int rgb, double strength) {
        for (int y = cy - radius; y <= cy + radius; y++) {
            for (int x = cx - radius; x <= cx + radius; x++) {
                double d = Math.hypot(x - cx, y - cy) / radius;
                if (d < 1.0) {
                    // Banded falloff keeps the retro look and reduces terminal redraws.
                    double band = Math.ceil((1.0 - d) * 4.0) / 4.0;
                    blend(x, y, rgb, strength * band);
                }
            }
        }
    }

    public static int mix(int a, int b, double t) {
        double k = Math.max(0.0, Math.min(1.0, t));
        int r = (int) (((a >> 16) & 255) * (1 - k) + ((b >> 16) & 255) * k);
        int g = (int) (((a >> 8) & 255) * (1 - k) + ((b >> 8) & 255) * k);
        int bl = (int) ((a & 255) * (1 - k) + (b & 255) * k);
        return (r << 16) | (g << 8) | bl;
    }

    public static TextColor color(int rgb) {
        return COLORS.computeIfAbsent(rgb, v -> new TextColor.RGB((v >> 16) & 255, (v >> 8) & 255, v & 255));
    }

    /** Writes the canvas into the cell buffer with its top-left cell at (col, row). */
    public void flush(ScreenBuffer buffer, int col, int row) {
        for (int y = 0; y + 1 < height; y += 2) {
            for (int x = 0; x < width; x++) {
                int top = pixels[y * width + x];
                int bottom = pixels[(y + 1) * width + x];
                if (top == bottom) {
                    buffer.setCell(col + x, row + y / 2, ' ', color(top), color(bottom));
                } else {
                    buffer.setCell(col + x, row + y / 2, '\u2580', color(top), color(bottom));
                }
            }
        }
    }
}
