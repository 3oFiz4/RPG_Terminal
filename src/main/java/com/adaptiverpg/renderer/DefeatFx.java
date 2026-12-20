package com.adaptiverpg.renderer;

/** Animated game over splash showing the hero with the currently equipped gear. */
public final class DefeatFx {

    private static final String[][] LETTERS = {
        {".XXXX", "X....", "X....", "X.XXX", "X...X", "X...X", ".XXX."}, // G
        {".XXX.", "X...X", "X...X", "XXXXX", "X...X", "X...X", "X...X"}, // A
        {"X...X", "XX.XX", "X.X.X", "X.X.X", "X...X", "X...X", "X...X"}, // M
        {"XXXXX", "X....", "X....", "XXXX.", "X....", "X....", "XXXXX"}, // E
        null,                                                            // spasi
        {".XXX.", "X...X", "X...X", "X...X", "X...X", "X...X", ".XXX."}, // O
        {"X...X", "X...X", "X...X", "X...X", "X...X", ".X.X.", "..X.."}, // V
        {"XXXXX", "X....", "X....", "XXXX.", "X....", "X....", "XXXXX"}, // E
        {"XXXX.", "X...X", "X...X", "XXXX.", "X.X..", "X..X.", "X...X"}  // R
    };

    private DefeatFx() {}

    public static void draw(PixelCanvas c, Sprite hero, long ms) {
        int w = c.width();
        int h = c.height();
        int cx = w / 2;
        c.clear(0x120308);
        c.glow(cx, h * 2 / 3, Math.max(12, h / 2), 0xB01828, 0.6);

        // Bara api naik pelan
        for (int i = 0; i < 70; i++) {
            int x = PixelArt.hash(i, 5) % w + (int) (Math.sin(ms / 300.0 + i) * 2);
            int y = h - 1 - (int) ((PixelArt.hash(i, 6) % h + ms * (8 + i % 14) / 1000) % h);
            c.set(x, y, i % 3 == 0 ? 0xFFB040 : 0xC0303A);
        }

        // Tulisan GAME OVER
        int scale = Math.max(1, Math.min((w - 4) / 53, h / 24));
        int x0 = cx - 53 * scale / 2;
        for (int n = 0; n < LETTERS.length; n++) {
            if (LETTERS[n] == null) {
                continue;
            }
            int y0 = h / 10 + (int) Math.round(Math.sin(ms / 250.0 + n) * scale * 0.4);
            for (int gy = 0; gy < 7; gy++) {
                for (int gx = 0; gx < 5; gx++) {
                    if (LETTERS[n][gy].charAt(gx) == 'X') {
                        int x = x0 + n * 6 * scale + gx * scale;
                        c.rect(x + 1, y0 + gy * scale + 1, scale, scale, PixelArt.OUTLINE);
                        c.rect(x, y0 + gy * scale, scale, scale, PixelCanvas.mix(0xFF6060, 0x8E2030, gy / 6.0));
                    }
                }
            }
        }

        // Hero dengan zirah dan senjata yang sedang dipakai
        int size = Math.max(1, Math.min(2, h / 40));
        PixelArt.sprite(c, hero, cx - HeroLook.BODY_CENTER * size, h * 4 / 5 - hero.getHeight() * size,
            size, -1, 0.0);
    }
}
