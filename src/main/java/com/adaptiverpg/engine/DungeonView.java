package com.adaptiverpg.engine;

import com.adaptiverpg.renderer.DungeonArt;
import com.adaptiverpg.renderer.PixelArt;
import com.adaptiverpg.renderer.Sprite;
import com.adaptiverpg.renderer.PixelCanvas;
import com.adaptiverpg.renderer.ScreenBuffer;

/** Camera-following dungeon view with torch light, plus the minimap. */
final class DungeonView {

    private static final int T = DungeonArt.TILE;

    private static final String[] HERO = {
        "..yyy...", ".yBBBy..", ".BsKsK.c", ".rsssB.c", "rrbybbsc", "rrbbbb..", ".r.b.b..", "...d.d.."
    };
    private static final String[] CHEST = {
        "........", ".YYYYYY.", "YYYYYYYY", "KKKyyKKK", "YssyysYY", "YYYYYYYY", "dYYYYYYd", "........"
    };
    private static final String[] MONSTER = {
        "........", "g......g", "gggggggg", "g#o##o#g", ".######.", ".#wKKw#.", "..####..", "..#..#.."
    };
    private static final String[] BOSS = {
        "w......w", "ww....ww", ".wrrrrw.", ".rorror.", ".rrrrrr.", "..wKwK..", ".dRRRRd.", ".d.RR.d."
    };
    private static final String[] SHRINE = {
        "...cc...", "..cwwc..", "..cwwc..", "...cc...", "..WWWW..", "...WW...", "..WWWW..", ".dddddd."
    };

    private DungeonView() {}

    static void draw(ScreenBuffer buffer, int col, int row, int cols, int rows, WorldMap map, long time,
                     Sprite hero, Sprite monster) {
        DungeonArt.Theme theme = DungeonArt.theme(map.getTheme());
        PixelCanvas c = new PixelCanvas(cols, rows);
        c.clear(theme.dark());

        int camX = camera(map.getPlayerX() * T + T / 2, c.width(), map.getWidth() * T);
        int camY = camera(map.getPlayerY() * T + T / 2, c.height(), map.getHeight() * T);

        for (int my = 0; my < map.getHeight(); my++) {
            for (int mx = 0; mx < map.getWidth(); mx++) {
                int x = mx * T - camX;
                int y = my * T - camY;
                if (x <= -T || y <= -T || x >= c.width() || y >= c.height()) {
                    continue;
                }
                drawTile(c, map, mx, my, x, y, theme, time);
            }
        }

        // Wall torches
        for (int my = 0; my < map.getHeight() - 1; my++) {
            for (int mx = 1; mx < map.getWidth() - 1; mx++) {
                if (hasTorch(map, mx, my)) {
                    DungeonArt.torch(c, mx * T - camX + 4, my * T - camY + 3, time, mx + my);
                }
            }
        }

        for (int my = 0; my < map.getHeight(); my++) {
            for (int mx = 0; mx < map.getWidth(); mx++) {
                if (map.getBossIdAt(mx, my).isPresent()) {
                    // Bos tampil ukuran penuh (20x16) supaya jauh lebih besar dari antek.
                    PixelArt.sprite(c, com.adaptiverpg.renderer.BossArt.sprite(map.getTheme()),
                        mx * T - camX - 6, my * T - camY - 9, 1, -1, 0.0);
                }
            }
        }

        int px = map.getPlayerX() * T - camX;
        int py = map.getPlayerY() * T - camY;
        for (int x = 1; x < 7; x++) {
            c.blend(px + x, py + 7, 0x000000, 0.45);
        }
        int bob = (int) ((time / 400) % 2);
        // Antek dan hero digambar kecil (8x8), pas satu petak.
        for (int my = 0; my < map.getHeight(); my++) {
            for (int mx = 0; mx < map.getWidth(); mx++) {
                if (map.getTile(mx, my) == WorldMap.Tile.ENEMY_CAMP) {
                    PixelArt.sprite(c, small("minion_map", MONSTER), mx * T - camX, my * T - camY - bob, 1, -1, 0.0);
                }
            }
        }
        // Versi kecil hero lengkap dengan zirah dan senjata yang dipakai.
        PixelArt.sprite(c, PixelArt.resize(hero, hero.getWidth() * 10 / hero.getHeight(), 10),
            px - 1, py - 2 - bob, 1, -1, 0.0);

        light(c, map, px + 4, py + 4, camX, camY, theme);
        c.flush(buffer, col, row);
    }

    private static Sprite small(String id, String[] rows) {
        return new Sprite(id, rows, com.adaptiverpg.renderer.ColorPalette.defaultSpritePalette(), '.');
    }

    private static int camera(int focus, int view, int world) {
        if (world <= view) {
            return -(view - world) / 2;
        }
        return Math.max(0, Math.min(world - view, focus - view / 2));
    }

    private static boolean hasTorch(WorldMap map, int mx, int my) {
        return map.getTile(mx, my) == WorldMap.Tile.WALL
            && map.getTile(mx, my + 1) != WorldMap.Tile.WALL
            && PixelArt.hash(mx, my + 41) % 4 == 0;
    }

    /** Darkness falls off with distance from the hero; torches keep their surroundings lit. */
    private static void light(PixelCanvas c, WorldMap map, int hx, int hy, int camX, int camY, DungeonArt.Theme theme) {
        for (int y = 0; y < c.height(); y++) {
            for (int x = 0; x < c.width(); x++) {
                double d = Math.hypot(x - hx, y - hy);
                double dark = d < 22 ? 0.0 : d < 32 ? 0.18 : d < 42 ? 0.36 : d < 52 ? 0.52 : 0.64;
                if (dark > 0.2) {
                    int mx = Math.floorDiv(x + camX, T);
                    int my = Math.floorDiv(y + camY, T);
                    for (int ty = my - 1; ty <= my; ty++) {
                        for (int tx = mx - 1; tx <= mx + 1; tx++) {
                            if (hasTorch(map, tx, ty)
                                && Math.hypot(x + camX - (tx * T + 4), y + camY - (ty * T + 3)) < 11) {
                                dark = 0.2;
                            }
                        }
                    }
                }
                if (dark > 0) {
                    c.blend(x, y, theme.dark(), dark);
                }
            }
        }
    }

    private static void drawTile(PixelCanvas c, WorldMap map, int mx, int my, int x, int y,
                                 DungeonArt.Theme theme, long time) {
        WorldMap.Tile tile = map.getTile(mx, my);
        if (tile == WorldMap.Tile.WALL) {
            DungeonArt.wall(c, x, y, mx, my, theme, map.getTile(mx, my + 1) != WorldMap.Tile.WALL);
            return;
        }
        if (tile == WorldMap.Tile.TALL_GRASS) {
            DungeonArt.grass(c, x, y, mx, my, theme, time);
            return;
        }
        DungeonArt.floor(c, x, y, mx, my, theme);
        int pulse = (int) ((time / 300 + mx) % 2);
        switch (tile) {
            case TREASURE -> {
                c.glow(x + 4, y + 4, 8 + pulse, 0xFFD040, 0.4);
                c.rect(x - 1, y, 10, 8, PixelArt.OUTLINE);
                c.rect(x, y + 1, 8, 2, 0xC98A2B);
                c.rect(x + 1, y + 1, 6, 1, 0xF0B850);
                c.rect(x, y + 4, 8, 3, 0x8A5A22);
                c.rect(x, y + 3, 8, 1, 0xFFD84A);
                c.rect(x + 1, y + 1, 1, 6, 0xFFD84A);
                c.rect(x + 6, y + 1, 1, 6, 0xFFD84A);
                c.rect(x + 3, y + 3, 2, 3, 0xFFF3A0);
                c.set(x + 1 + (int) ((time / 250) % 6), y, 0xFFF7C0);
            }
            case ENEMY_CAMP -> c.glow(x + 4, y + 4, 8 + pulse, 0xFF5030, 0.35);
            case BOSS -> {
                c.glow(x + 4, y + 4, 8 + pulse, 0xFF2020, 0.5);
                
            }
            case FINAL_BOSS -> {
                c.glow(x + 4, y + 4, 10 + pulse, 0xC040FF, 0.65);
                
            }
            case SHRINE -> {
                c.glow(x + 4, y + 3, 7 + pulse, 0x40E0FF, 0.5);
                PixelArt.icon(c, SHRINE, x, y);
            }
            case PORTAL -> {
                int spin = (int) ((time / 110) % 8);
                for (int py = 0; py < T; py++) {
                    for (int px = 0; px < T; px++) {
                        double d = Math.hypot(px - 3.5, py - 3.5);
                        if (d > 4.0) continue;
                        double a = Math.atan2(py - 3.5, px - 3.5) / Math.PI * 4 + 4;
                        boolean arm = ((int) (a + d + spin)) % 3 == 0;
                        c.set(x + px, y + py, d > 3.2 ? 0x8E5BFF : arm ? 0xE8D8FF : 0x3A1C78);
                    }
                }
            }
            default -> { }
        }
    }

    /** One terminal cell per map tile; returns nothing but color blocks and markers. */
    static void minimap(ScreenBuffer buffer, int col, int row, WorldMap map, long time) {
        DungeonArt.Theme theme = DungeonArt.theme(map.getTheme());
        for (int y = 0; y < map.getHeight(); y++) {
            for (int x = 0; x < map.getWidth(); x++) {
                char ch = ' ';
                int fg = 0xFFFFFF;
                int bg = theme.floor();
                switch (map.getTile(x, y)) {
                    case WALL -> bg = theme.brick();
                    case TALL_GRASS -> { ch = '"'; fg = theme.accent(); }
                    case SHRINE -> { ch = '+'; fg = 0x86F1FF; }
                    case ENEMY_CAMP -> { ch = 'E'; fg = 0xFF7070; }
                    case TREASURE -> { ch = 'T'; fg = 0xFFD84A; }
                    case BOSS -> { ch = 'B'; bg = 0x8E2030; }
                    case FINAL_BOSS -> { ch = 'X'; bg = 0x6E2E86; }
                    case PORTAL -> { ch = '>'; bg = 0x3A1C78; }
                    default -> { }
                }
                if (x == map.getPlayerX() && y == map.getPlayerY()) {
                    ch = '@';
                    fg = 0x14101C;
                    bg = (time / 400) % 2 == 0 ? 0xFFD84A : 0xFFF3A0;
                }
                buffer.setCell(col + x, row + y, ch, PixelCanvas.color(fg), PixelCanvas.color(bg));
            }
        }
    }
}
