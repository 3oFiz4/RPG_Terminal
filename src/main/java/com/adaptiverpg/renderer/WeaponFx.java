package com.adaptiverpg.renderer;

/** Animasi serangan biasa yang berbeda untuk tiap jenis senjata; {@code p} berjalan 0 sampai 1. */
public final class WeaponFx {

    private WeaponFx() {}

    public static void draw(PixelCanvas c, HeroLook.Style style, Element e, double p, boolean crit,
                            int cx, int cy, int fromX) {
        if (p >= 0.95) {
            return;
        }
        int hot = crit ? 0xFFE04A : e.hot;
        double grow = Math.min(1.0, p * 2.4);
        switch (style) {
            case KATANA -> {
                line(c, cx - 18, cy + 14, grow, 36, -28, hot, e.mid);
                if (p > 0.25) {
                    line(c, cx - 18, cy - 12, Math.min(1.0, (p - 0.25) * 2.8), 36, 24, hot, e.mid);
                }
            }
            case SPEAR -> {
                for (int i = -1; i <= 1; i++) {
                    line(c, cx - 28, cy + i * 6, grow, 34 - Math.abs(i) * 8, 0, hot, e.mid);
                }
            }
            case BOW -> {
                int x = (int) (fromX + (cx - fromX) * Math.min(1.0, p * 2.0));
                line(c, x - 12, cy, 1.0, 12, 0, 0xC98A2B, 0x8A5A22);
                for (int i = 0; i < 4; i++) {
                    c.set(x + i, cy - 3 + i, hot);
                    c.set(x + i, cy + 3 - i, hot);
                }
            }
            case DAGGER -> {
                for (int i = 0; i < 3; i++) {
                    if (p > i * 0.2) {
                        line(c, cx - 10 + i * 6, cy - 10 + i * 4, Math.min(1.0, (p - i * 0.2) * 5), 10, 12, hot, e.mid);
                    }
                }
            }
            case HAMMER -> {
                int floor = cy + 14;
                for (int r = 0; r < 3; r++) {
                    double radius = p * 30 - r * 6;
                    if (radius > 0) {
                        for (int i = 0; i <= 80; i++) {
                            double a = Math.PI + i * Math.PI / 80;
                            c.blend(cx + (int) (Math.cos(a) * radius), floor + (int) (Math.sin(a) * radius * 0.5),
                                hot, 1 - p);
                        }
                    }
                }
            }
            case TRIDENT -> {
                for (int i = -1; i <= 1; i++) {
                    line(c, cx - 26, cy + i * 8, grow, 34, -i * 3, hot, e.mid);
                }
            }
            case STAFF -> {
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6 + p * 3;
                    int dx = (int) (Math.cos(a) * p * 24);
                    int dy = (int) (Math.sin(a) * p * 16);
                    c.rect(cx + dx - 1, cy + dy - 1, 3, 3, i % 2 == 0 ? hot : e.mid);
                }
            }
            case CLAW -> {
                for (int i = -1; i <= 1; i++) {
                    line(c, cx + 8 + i * 7, cy - 14, grow, -16, 28, hot, e.mid);
                }
            }
            case MACE -> {
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    int r = (int) (4 + p * 16);
                    line(c, cx + (int) (Math.cos(a) * r), cy + (int) (Math.sin(a) * r), 1.0 - p,
                        (int) Math.round(Math.cos(a) * 9), (int) Math.round(Math.sin(a) * 9) + 1, hot, e.mid);
                }
            }
            case KERIS -> {
                for (int i = 0; i <= 36 * grow; i++) {
                    int y = cy + (int) Math.round(Math.sin(i / 3.0) * 5);
                    c.set(cx - 22 + i, y, hot);
                    c.set(cx - 22 + i, y + 1, e.mid);
                }
            }
            case KUJANG -> {
                line(c, cx - 14, cy - 12, grow, 20, 12, hot, e.mid);
                if (p > 0.3) {
                    line(c, cx + 6, cy, Math.min(1.0, (p - 0.3) * 4), -18, 12, hot, e.mid);
                }
            }
            case AXE, SCYTHE, SWORD, SCIMITAR -> {
                boolean wide = style == HeroLook.Style.SCYTHE;
                int radius = style == HeroLook.Style.SWORD ? 14 : wide ? 20 : 17;
                int thickness = style == HeroLook.Style.AXE ? 7 : 4;
                for (int i = 0; i <= 80; i++) {
                    double k = i / 80.0;
                    if (k > grow || k < (p - 0.45) * 2) {
                        continue;
                    }
                    double a = (wide ? -3.0 : -2.2) + k * (wide ? 5.0 : 3.4);
                    for (int t = 0; t < 1 + (int) (thickness * k); t++) {
                        c.set(cx - (int) Math.round(Math.cos(a) * (radius - t)),
                            cy + (int) Math.round(Math.sin(a) * (radius - t)), t == 0 ? hot : e.mid);
                    }
                }
            }
        }
        c.glow(cx, cy, crit ? 20 : 14, e.mid, 0.4 * (1 - p));
    }

    private static void line(PixelCanvas c, int x, int y, double grow, int dx, int dy, int hot, int edge) {
        int steps = Math.max(Math.abs(dx), Math.abs(dy));
        for (int i = 0; i <= steps * grow; i++) {
            int px = x + dx * i / steps;
            int py = y + dy * i / steps;
            c.set(px, py, hot);
            c.set(px, py + 1, edge);
        }
    }
}
