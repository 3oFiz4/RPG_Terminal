package com.adaptiverpg.renderer;

import com.googlecode.lanterna.TextColor;

/** Sprite painting (outline, shading, flash, dissolve), tiny icons and a 3x5 damage font. */
public final class PixelArt {

    public static final int OUTLINE = 0x0B0810;

    private PixelArt() {}

    public static int symbolColor(char s) {
        return switch (s) {
            case '#' -> 0x4E9A3C;
            case 'g' -> 0x9BE05A;
            case 'G' -> 0x2F6B33;
            case 'o' -> 0xFF4438;
            case 'O' -> 0x5F8A3A;
            case 'd' -> 0x55506A;
            case 'K' -> 0x14101C;
            case 'w' -> 0xF4F1E6;
            case 'W' -> 0xB9B4C2;
            case 'b' -> 0x4C8DF6;
            case 'B' -> 0x2A4AA8;
            case 'c' -> 0x86F1FF;
            case 'C' -> 0x2FA8C4;
            case 'y' -> 0xFFD84A;
            case 'Y' -> 0xC98A2B;
            case 'r' -> 0xD6343C;
            case 'R' -> 0x8E2030;
            case 'm' -> 0xE46BF0;
            case 'M' -> 0x6E2E86;
            case 's' -> 0xE8B489;
            default -> 0xC8C8C8;
        };
    }

    /** Maps the ANSI flash colors used by the animation state onto RGB. */
    public static int flashRgb(TextColor c) {
        if (c == TextColor.ANSI.RED_BRIGHT) return 0xFF3030;
        if (c == TextColor.ANSI.CYAN) return 0x60E8FF;
        return 0xFFFFFF;
    }

    /**
     * Draws a sprite scaled by {@code scale} with a dark outline and light-to-dark shading.
     *
     * @param flashRgb tint color, or -1 for none
     * @param dissolve 0 = intact, 1 = fully disintegrated
     */
    public static void sprite(PixelCanvas canvas, Sprite sprite, int ox, int oy, int scale,
                              int flashRgb, double dissolve) {
        if (dissolve <= 0.0) {
            for (int sy = 0; sy < sprite.getHeight(); sy++) {
                for (int sx = 0; sx < sprite.getWidth(); sx++) {
                    if (!sprite.isTransparent(sx, sy)) {
                        canvas.rect(ox + sx * scale - 1, oy + sy * scale, scale + 2, scale, OUTLINE);
                        canvas.rect(ox + sx * scale, oy + sy * scale - 1, scale, scale + 2, OUTLINE);
                    }
                }
            }
        }
        for (int sy = 0; sy < sprite.getHeight(); sy++) {
            for (int sx = 0; sx < sprite.getWidth(); sx++) {
                if (sprite.isTransparent(sx, sy)) {
                    continue;
                }
                double gone = (hash(sx, sy) % 100) / 100.0;
                if (dissolve > 0.0 && gone < dissolve * 0.6) {
                    continue;
                }
                int base = symbolColor(sprite.getSymbolAt(sx, sy));
                if (sprite.isTransparent(sx, sy - 1)) {
                    base = PixelCanvas.mix(base, 0xFFFFFF, 0.28);
                } else if (sprite.isTransparent(sx, sy + 1) || sprite.isTransparent(sx + 1, sy)) {
                    base = PixelCanvas.mix(base, 0x000000, 0.28);
                }
                if (flashRgb >= 0) {
                    base = PixelCanvas.mix(base, flashRgb, 0.72);
                }
                int lift = dissolve > 0.0 ? (int) (dissolve * dissolve * (6 + hash(sy, sx) % 14)) : 0;
                int drift = dissolve > 0.0 ? (int) (dissolve * ((hash(sx + 7, sy) % 11) - 5)) : 0;
                canvas.rect(ox + sx * scale + drift, oy + sy * scale - lift, scale, scale, base);
            }
        }
    }

    /** Doubles a sprite with Scale2x, which rounds off diagonal stair-steps. */
    public static Sprite upscale(Sprite s) {
        String[] rows = new String[s.getHeight() * 2];
        for (int y = 0; y < s.getHeight(); y++) {
            StringBuilder top = new StringBuilder();
            StringBuilder bottom = new StringBuilder();
            for (int x = 0; x < s.getWidth(); x++) {
                char p = s.getSymbolAt(x, y);
                char a = y > 0 ? s.getSymbolAt(x, y - 1) : ' ';
                char b = x < s.getWidth() - 1 ? s.getSymbolAt(x + 1, y) : ' ';
                char c = x > 0 ? s.getSymbolAt(x - 1, y) : ' ';
                char d = y < s.getHeight() - 1 ? s.getSymbolAt(x, y + 1) : ' ';
                top.append(c == a && c != d && a != b ? a : p).append(a == b && a != c && b != d ? b : p);
                bottom.append(d == c && d != b && c != a ? c : p).append(b == d && b != a && d != c ? d : p);
            }
            rows[y * 2] = top.toString();
            rows[y * 2 + 1] = bottom.toString();
        }
        return new Sprite(s.getId() + "_hd", rows, s.getPalette());
    }

    /** Resizes a sprite to a new width and height (nearest neighbour). */
    public static Sprite resize(Sprite s, int width, int height) {
        String[] rows = new String[height];
        for (int y = 0; y < height; y++) {
            StringBuilder row = new StringBuilder();
            for (int x = 0; x < width; x++) {
                row.append(s.getSymbolAt(x * s.getWidth() / width, y * s.getHeight() / height));
            }
            rows[y] = row.toString();
        }
        return new Sprite(s.getId() + "_small", rows, s.getPalette());
    }

    /** Draws a tiny icon from rows of sprite symbols ('.' is transparent). */
    public static void icon(PixelCanvas canvas, String[] rows, int ox, int oy) {
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                char s = rows[y].charAt(x);
                if (s != '.') {
                    canvas.set(ox + x, oy + y, symbolColor(s));
                }
            }
        }
    }

    private static final String[] DIGITS = {
        "111101101101111", "010110010010111", "111001111100111", "111001111001111", "101101111001001",
        "111100111001111", "111100111101111", "111001010010010", "111101111101111", "111101111001111"
    };
    private static final String MINUS = "000000111000000";
    private static final String PLUS = "000010111010000";

    /** Chunky outlined number such as "-34" or "+20", centred on cx. */
    public static void number(PixelCanvas canvas, String text, int cx, int y, int rgb, int scale) {
        int advance = 4 * scale;
        int x0 = cx - (text.length() * advance - scale) / 2;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < text.length(); i++) {
                char ch = text.charAt(i);
                String glyph = ch == '-' ? MINUS : ch == '+' ? PLUS : Character.isDigit(ch) ? DIGITS[ch - '0'] : null;
                if (glyph == null) {
                    continue;
                }
                for (int p = 0; p < 15; p++) {
                    if (glyph.charAt(p) != '1') {
                        continue;
                    }
                    int px = x0 + i * advance + (p % 3) * scale;
                    int py = y + (p / 3) * scale;
                    if (pass == 0) {
                        canvas.rect(px - 1, py - 1, scale + 2, scale + 2, OUTLINE);
                    } else {
                        canvas.rect(px, py, scale, scale, rgb);
                    }
                }
            }
        }
    }

    public static int hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return (h ^ (h >>> 16)) & 0x7FFFFFFF;
    }
}
