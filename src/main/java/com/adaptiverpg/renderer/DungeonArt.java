package com.adaptiverpg.renderer;

/** Procedural dungeon textures: 8x8 map tiles, torches and the battle-arena backdrop. */
public final class DungeonArt {

    public static final int TILE = 8;

    /** Color scheme per stage: mossy ruins for stage 1, lava obsidian for stage 2. */
    public record Theme(int brick, int brickLight, int mortar, int floor, int floorAlt, int accent, int dark) {}

    public static final Theme DESERT = new Theme(0xB07A3E, 0xE0B066, 0x5A3B1A, 0xC9A460, 0xD4B06C, 0x6E8B2E, 0x140C04);
    public static final Theme ICE = new Theme(0x5C87B8, 0xB8E4FF, 0x1E3556, 0x9CC4DC, 0xAAD0E6, 0xE8F8FF, 0x040A16);
    public static final Theme VOLCANO = new Theme(0x4A2420, 0x8A3A28, 0x190806, 0x2E1C1A, 0x3A221E, 0xFF6A1F, 0x0C0201);

    private DungeonArt() {}

    private static final Theme[] THEMES = {DESERT, ICE, VOLCANO,
        new Theme(0x2F5A34, 0x6FA85A, 0x0F2414, 0x34422A, 0x3C4C30, 0xA8F03C, 0x040C05),
        new Theme(0x55506A, 0x8C88A0, 0x1C1A28, 0x2E2C3A, 0x36343F, 0x9A6CFF, 0x05040A),
        new Theme(0x7A3C80, 0xF09AE8, 0x2A1030, 0x3C2848, 0x463054, 0xFF7AD8, 0x0C0410),
        new Theme(0x3A4C8A, 0x8AA8F0, 0x101838, 0x2A3050, 0x323A5C, 0xFFE24A, 0x03060F),
        new Theme(0x241838, 0x5A3C90, 0x08040F, 0x120C1E, 0x181028, 0x40FFE0, 0x010004)};

    public static Theme theme(int stage) {
        return THEMES[stage % THEMES.length];
    }

    public static void floor(PixelCanvas c, int ox, int oy, int mx, int my, Theme t) {
        for (int y = 0; y < TILE; y++) {
            for (int x = 0; x < TILE; x++) {
                int color = (mx + my) % 2 == 0 ? t.floor() : t.floorAlt();
                int n = PixelArt.hash(mx * TILE + x, my * TILE + y) % 17;
                if (x == 0 || y == 0) color = PixelCanvas.mix(color, 0x000000, 0.22);
                else if (n == 0) color = PixelCanvas.mix(color, 0xFFFFFF, 0.14);
                else if (n == 1) color = PixelCanvas.mix(color, 0x000000, 0.30);
                c.set(ox + x, oy + y, color);
            }
        }
    }

    public static void wall(PixelCanvas c, int ox, int oy, int mx, int my, Theme t, boolean openBelow) {
        for (int y = 0; y < TILE; y++) {
            for (int x = 0; x < TILE; x++) {
                int course = y / 4;
                int bx = x + (course % 2) * 4 + mx * TILE;
                int color = t.brick();
                if (y % 4 == 3 || bx % 8 == 7) color = t.mortar();
                else if (y % 4 == 0) color = t.brickLight();
                else if (PixelArt.hash(mx * TILE + x, my * TILE + y) % 11 == 0) color = PixelCanvas.mix(color, t.mortar(), 0.5);
                if (openBelow && y >= 6) color = PixelCanvas.mix(color, 0x000000, 0.5);
                c.set(ox + x, oy + y, color);
            }
        }
        if (PixelArt.hash(mx, my) % 5 == 0) {
            int moss = t.accent();
            c.set(ox + 1, oy, moss);
            c.set(ox + 2, oy, moss);
            c.set(ox + 2, oy + 1, PixelCanvas.mix(moss, 0, 0.3));
            c.set(ox + 5, oy, moss);
        }
    }

    public static void grass(PixelCanvas c, int ox, int oy, int mx, int my, Theme t, long time) {
        floor(c, ox, oy, mx, my, t);
        int sway = (int) ((time / 450 + mx) % 2);
        for (int i = 0; i < 5; i++) {
            int bx = 1 + PixelArt.hash(mx + i, my) % 6;
            int by = 3 + PixelArt.hash(my, mx + i) % 5;
            int tall = 2 + PixelArt.hash(i, mx * 31 + my) % 2;
            for (int k = 0; k < tall; k++) {
                int color = k == tall - 1 ? PixelCanvas.mix(t.accent(), 0xFFFFFF, 0.3) : PixelCanvas.mix(t.accent(), 0, 0.15);
                c.set(ox + bx + (k == tall - 1 ? sway : 0), oy + by - k, color);
            }
        }
    }

    public static void torch(PixelCanvas c, int x, int y, long time, int seed) {
        int frame = (int) ((time / 130 + seed) % 3);
        c.glow(x, y, 9, 0xFF9A2E, 0.34 + frame * 0.04);
        c.rect(x - 1, y + 2, 2, 4, 0x6B4423);
        c.rect(x - 1, y, 2, 2, 0xFF7A18);
        c.set(x - 1 + (frame % 2), y - 1, 0xFFC22E);
        c.set(x - (frame % 2), y, 0xFFF3A0);
        c.set(x - 1 + (frame / 2), y - 2 - (frame % 2), 0xFF5A10);
    }

    /** Back wall with arches and banners, flagstone floor, torches and drifting embers. */
    public static void arena(PixelCanvas c, Theme t, long time) {
        int w = c.width();
        int h = c.height();
        int floorY = h - Math.max(8, h / 4);
        for (int y = 0; y < floorY; y++) {
            for (int x = 0; x < w; x++) {
                int course = y / 5;
                int bx = x + (course % 2) * 6;
                int color = PixelCanvas.mix(t.brick(), t.mortar(), 0.45);
                if (y % 5 == 4 || bx % 12 == 11) color = t.mortar();
                else if (y % 5 == 0) color = PixelCanvas.mix(t.brickLight(), t.mortar(), 0.45);
                else if (PixelArt.hash(bx / 12, course) % 4 == 0) color = PixelCanvas.mix(color, t.mortar(), 0.35);
                // darker toward the ceiling
                c.set(x, y, PixelCanvas.mix(color, t.dark(), 0.65 * (1.0 - (double) y / floorY)));
            }
        }
        for (int ax = w / 8; ax < w - 8; ax += Math.max(24, w / 4)) {
            arch(c, ax + 6, floorY, Math.min(22, floorY - 6), t);
        }
        for (int y = floorY; y < h; y++) {
            int row = (y - floorY) / 3;
            int slab = 10 + row * 3;
            for (int x = 0; x < w; x++) {
                int sx = x - w / 2 + 4000 * slab + (row % 2) * slab / 2;
                int color = (sx / slab) % 2 == 0 ? t.floor() : t.floorAlt();
                if ((y - floorY) % 3 == 0 || sx % slab == 0) color = PixelCanvas.mix(color, 0, 0.35);
                if (y == floorY) color = PixelCanvas.mix(t.brickLight(), 0, 0.2);
                c.set(x, y, color);
            }
        }
        int step = Math.max(24, w / 4);
        for (int i = 0, tx = step / 2 + w / 8 - 6; tx < w - 4; i++, tx += step) {
            torch(c, tx, Math.max(8, floorY / 2 - 4), time, i);
        }
        for (int i = 0; i < w / 6; i++) {
            int speed = 90 + PixelArt.hash(i, 3) % 160;
            int y = h - 1 - (int) ((time / speed + PixelArt.hash(i, 9)) % h);
            int x = (PixelArt.hash(i, 5) % w) + (int) Math.round(Math.sin(y / 5.0 + i) * 2);
            c.blend(x, y, t.accent(), 0.55);
        }
    }

    private static void arch(PixelCanvas c, int cx, int floorY, int tall, Theme t) {
        int half = 6;
        for (int y = floorY - tall; y < floorY; y++) {
            for (int x = cx - half - 1; x <= cx + half + 1; x++) {
                int dy = (floorY - tall + half) - y;
                double r = dy > 0 ? Math.hypot(x - cx, dy) : Math.abs(x - cx);
                if (r <= half) c.set(x, y, PixelCanvas.mix(t.dark(), t.mortar(), 0.25));
                else if (r <= half + 1.4) c.set(x, y, PixelCanvas.mix(t.brickLight(), t.mortar(), 0.3));
            }
        }
        for (int x = cx - 4; x <= cx + 4; x += 2) {
            c.rect(x, floorY - tall + 5, 1, tall - 5, PixelCanvas.mix(t.mortar(), 0x808090, 0.25));
        }
    }
}
