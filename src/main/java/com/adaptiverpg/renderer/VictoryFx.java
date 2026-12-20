package com.adaptiverpg.renderer;

/** Animated victory splash: light rays, fireworks, confetti and a big gold VICTORY. */
public final class VictoryFx {

    private static final String[][] LETTERS = {
        {"X...X", "X...X", "X...X", "X...X", "X...X", ".X.X.", "..X.."}, // V
        {"XXXXX", "..X..", "..X..", "..X..", "..X..", "..X..", "XXXXX"}, // I
        {".XXXX", "X....", "X....", "X....", "X....", "X....", ".XXXX"}, // C
        {"XXXXX", "..X..", "..X..", "..X..", "..X..", "..X..", "..X.."}, // T
        {".XXX.", "X...X", "X...X", "X...X", "X...X", "X...X", ".XXX."}, // O
        {"XXXX.", "X...X", "X...X", "XXXX.", "X.X..", "X..X.", "X...X"}, // R
        {"X...X", "X...X", ".X.X.", "..X..", "..X..", "..X..", "..X.."}  // Y
    };
    private static final int[] COLORS = {0xFFD84A, 0xFF5A5A, 0x60E8FF, 0x9BE05A, 0xE46BF0};

    private VictoryFx() {}

    /** @param ms milliseconds since the victory screen appeared */
    public static void draw(PixelCanvas c, long ms) {
        int w = c.width();
        int h = c.height();
        int cx = w / 2;
        int cy = h / 2;

        // Sinar berputar di belakang tulisan
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double angle = Math.atan2(y - cy, x - cx) + ms / 900.0;
                c.set(x, y, Math.floor(angle * 16 / Math.PI) % 2 == 0 ? 0x2A1650 : 0x140A2C);
            }
        }
        c.glow(cx, cy, Math.max(12, w / 3), 0xFFB030, 0.55);

        // Kembang api meledak bergantian
        for (int f = 0; f < 6; f++) {
            long age = ms - f * 250L;
            if (age < 0) {
                continue;
            }
            double t = (age % 900) / 900.0;
            int fx = w / 8 + PixelArt.hash(f, 3) % Math.max(1, w * 3 / 4);
            int fy = h / 8 + PixelArt.hash(f, 9) % Math.max(1, h / 2);
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12;
                double reach = t * h / 3.0;
                int px = fx + (int) (Math.cos(a) * reach);
                int py = fy + (int) (Math.sin(a) * reach + t * t * 8);
                if (t < 0.85) {
                    c.rect(px, py, 2, 2, COLORS[f % COLORS.length]);
                }
            }
        }

        // Confetti jatuh
        for (int i = 0; i < 90; i++) {
            int x = PixelArt.hash(i, 1) % w + (int) (Math.sin(ms / 200.0 + i) * 2);
            int y = (int) ((PixelArt.hash(i, 2) % h + ms * (20 + i % 30) / 1000) % h);
            c.rect(x, y, 1, 2, COLORS[i % COLORS.length]);
        }

        // Tulisan VICTORY: huruf jatuh satu per satu lalu bergelombang
        int scale = Math.max(1, Math.min((w - 4) / 41, (h - 4) / 9));
        int x0 = cx - 41 * scale / 2;
        for (int n = 0; n < LETTERS.length; n++) {
            double drop = Math.min(1.0, Math.max(0.0, (ms - n * 70) / 250.0));
            if (drop == 0.0) {
                continue;
            }
            int wave = (int) Math.round(Math.sin(ms / 140.0 - n * 0.8) * scale * 0.6);
            int top = cy - 7 * scale / 2;
            int y0 = (int) (-7 * scale + (top + 7 * scale) * drop) + wave;
            for (int pass = 0; pass < 2; pass++) {
                for (int gy = 0; gy < 7; gy++) {
                    for (int gx = 0; gx < 5; gx++) {
                        if (LETTERS[n][gy].charAt(gx) != 'X') {
                            continue;
                        }
                        int x = x0 + n * 6 * scale + gx * scale;
                        int y = y0 + gy * scale;
                        if (pass == 0) {
                            c.rect(x - 1, y - 1, scale + 2, scale + 3, PixelArt.OUTLINE);
                        } else {
                            boolean shine = Math.floorMod((x + y) / 2 - (int) (ms / 25), 60) < 4;
                            c.rect(x, y, scale, scale,
                                shine ? 0xFFFFFF : PixelCanvas.mix(0xFFF3A0, 0xFF9A1A, gy / 6.0));
                        }
                    }
                }
            }
        }
    }
}
