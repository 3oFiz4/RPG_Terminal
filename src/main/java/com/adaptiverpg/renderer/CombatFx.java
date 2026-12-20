package com.adaptiverpg.renderer;

/** Frame-by-frame battle effects; {@code p} runs from 0 to 1. */
public final class CombatFx {

    public enum Kind { NONE, SLASH, FIREBALL, CLAW, PARRY, HEAL, SHIELD }

    private CombatFx() {}

    public static void draw(PixelCanvas c, Kind kind, double p, boolean crit, int cx, int cy, int fromX) {
        draw(c, kind, p, crit, cx, cy, fromX, Element.FIRE);
    }

    public static void draw(PixelCanvas c, Kind kind, double p, boolean crit, int cx, int cy, int fromX, Element e) {
        switch (kind) {
            case SLASH -> {
                arc(c, cx, cy, p, 14, -1, crit ? 0xFFE04A : 0x9EEBFF);
                if (crit) arc(c, cx, cy, p, 12, 1, 0xFF8A2E);
                sparks(c, cx, cy, p, crit ? 46 : 24, crit ? 0xFFE04A : 0xFFFFFF, 0xFF7A20);
                if (crit && p < 0.5) star(c, cx, cy, (int) (8 + p * 24));
            }
            case FIREBALL -> {
                if (p < 0.45) {
                    int x = (int) (fromX + (cx - fromX) * (p / 0.45));
                    for (int i = 10; i >= 0; i--) {
                        int tx = x - (cx > fromX ? i * 2 : -i * 2);
                        int ty = cy + (int) Math.round(Math.sin(i + p * 40) * i / 4.0);
                        ball(c, tx, ty, Math.max(1, 5 - i / 2), i < 2 ? e.hot : i < 6 ? e.mid : e.cool);
                    }
                    c.glow(x, cy, 12, e.mid, 0.45);
                } else {
                    double k = (p - 0.45) / 0.55;
                    c.glow(cx, cy, (int) (8 + k * 18), e.mid, 0.8 * (1 - k));
                    sparks(c, cx, cy, k, 70, e.hot, e.cool);
                }
            }
            case CLAW -> {
                for (int i = -1; i <= 1; i++) {
                    int len = (int) (24 * Math.min(1.0, p * 2.2));
                    for (int s = 0; s < len && p < 0.8; s++) {
                        int x = cx + 9 + i * 7 - s * 3 / 4;
                        int y = cy - 12 + s;
                        c.set(x, y, 0xFFFFFF);
                        c.set(x + 1, y, 0xFF3A3A);
                        c.set(x - 1, y, 0x8E1020);
                    }
                }
                sparks(c, cx, cy, p, 22, 0xFF5050, 0x8E1020);
            }
            case PARRY -> {
                ring(c, cx, cy, (int) (4 + p * 20), 0x9EEBFF, 1 - p);
                ring(c, cx, cy, (int) (2 + p * 13), 0xFFFFFF, 1 - p);
                if (p < 0.6) star(c, cx, cy, 10);
                sparks(c, cx, cy, p, 30, 0xFFFFFF, 0x2FA8C4);
            }
            case HEAL -> {
                c.glow(cx, cy, 18, 0x40FF80, 0.45 * (1 - p));
                for (int i = 0; i < 14; i++) {
                    int x = cx - 14 + PixelArt.hash(i, 1) % 29;
                    int y = cy + 12 - (int) (p * (14 + PixelArt.hash(i, 2) % 18)) - PixelArt.hash(i, 3) % 6;
                    c.rect(x - 1, y, 3, 1, 0x7CFF9E);
                    c.rect(x, y - 1, 1, 3, 0xE8FFE8);
                }
            }
            case SHIELD -> {
                for (int r = 17; r <= 18; r++) ring(c, cx, cy, r, 0x60C8FF, 0.9 - p * 0.5);
                c.glow(cx, cy, 17, 0x3080FF, 0.35 * (1 - p));
            }
            case NONE -> { }
        }
    }

    /** Element-specific particles drawn over the hit. */
    public static void elemental(PixelCanvas c, Element e, double p, int cx, int cy) {
        if (e == Element.NEUTRAL || p >= 0.95) {
            return;
        }
        for (int i = 0; i < 26; i++) {
            int r = PixelArt.hash(i, 21);
            int dx = r % 33 - 16;
            int color = i % 3 == 0 ? e.hot : i % 3 == 1 ? e.mid : e.cool;
            switch (e) {
                case FIRE -> ball(c, cx + dx, cy + 14 - (int) (p * (10 + r % 22)), Math.max(0, (int) (3 * (1 - p))), color);
                case POISON -> ring(c, cx + dx, cy + 12 - (int) (p * (8 + r % 20)), 1 + r % 3, color, 1 - p);
                case ICE, CRYSTAL -> {
                    int h = (int) ((6 + r % 12) * Math.min(1.0, p * 3));
                    for (int k = 0; k < h; k++) {
                        int half = (h - k) / 5;
                        int y = e == Element.ICE ? cy + 14 - k : cy - 16 + (int) (p * 20) + r % 8 + k / 2;
                        for (int w = -half; w <= half; w++) c.set(cx + dx + w, y, k > h - 4 ? e.hot : color);
                    }
                }
                case THUNDER -> {
                    if (i < 4) {
                        int x = cx - 12 + i * 8;
                        for (int y = 0; y < cy + 12; y++) {
                            x += PixelArt.hash(y / 3 + i, (int) (p * 10)) % 3 - 1;
                            c.set(x, y, e.hot);
                            c.set(x + 1, y, e.mid);
                        }
                    }
                }
                case SAND, DARK, VOID -> {
                    double a = i * 0.7 + p * (e == Element.SAND ? 12 : -7);
                    double radius = e == Element.SAND ? 6 + r % 14 : 24 * (1 - p) + r % 5;
                    ball(c, cx + (int) (Math.cos(a) * radius), cy + (int) (Math.sin(a) * radius * 0.7),
                        e == Element.SAND ? i % 2 : 1 + i % 2, color);
                }
                default -> { }
            }
        }
        c.glow(cx, cy, 18, e.mid, 0.4 * (1 - p));
    }

    private static void arc(PixelCanvas c, int cx, int cy, double p, int radius, int dir, int color) {
        double head = Math.min(1.0, p * 2.4);
        double fade = Math.max(0.0, (p - 0.45) * 2.0);
        for (int i = 0; i <= 60; i++) {
            double k = i / 60.0;
            if (k > head || k < fade) continue;
            double a = -2.2 + k * 3.4;
            for (int thick = 0; thick < 1 + (int) (4 * k); thick++) {
                int x = cx + (int) Math.round(Math.cos(a) * (radius - thick)) * dir;
                int y = cy + (int) Math.round(Math.sin(a) * (radius - thick));
                c.set(x, y, thick == 0 ? 0xFFFFFF : color);
            }
        }
    }

    private static void sparks(PixelCanvas c, int cx, int cy, double p, int count, int hot, int cool) {
        for (int i = 0; i < count; i++) {
            double a = (PixelArt.hash(i, 11) % 628) / 100.0;
            double speed = 8 + PixelArt.hash(i, 13) % 22;
            if (p > 0.45 + (PixelArt.hash(i, 17) % 55) / 100.0) continue;
            int x = cx + (int) Math.round(Math.cos(a) * speed * p);
            int y = cy + (int) Math.round(Math.sin(a) * speed * p * 0.8 + 14 * p * p);
            int color = PixelCanvas.mix(hot, cool, p * 1.4);
            c.set(x, y, color);
            if (i % 3 == 0) c.set(x + 1, y, color);
        }
    }

    private static void star(PixelCanvas c, int cx, int cy, int size) {
        for (int i = -size; i <= size; i++) {
            c.set(cx + i, cy, 0xFFFFFF);
            c.set(cx, cy + i, 0xFFFFFF);
            if (Math.abs(i) <= size / 2) {
                c.set(cx + i, cy + i, 0xFFF3A0);
                c.set(cx + i, cy - i, 0xFFF3A0);
            }
        }
    }

    private static void ball(PixelCanvas c, int cx, int cy, int r, int color) {
        for (int y = -r; y <= r; y++)
            for (int x = -r; x <= r; x++)
                if (x * x + y * y <= r * r) c.set(cx + x, cy + y, color);
    }

    private static void ring(PixelCanvas c, int cx, int cy, int r, int color, double alpha) {
        for (int i = 0; i < 120; i++) {
            double a = i * Math.PI / 60;
            c.blend(cx + (int) Math.round(Math.cos(a) * r), cy + (int) Math.round(Math.sin(a) * r), color, alpha);
        }
    }
}
