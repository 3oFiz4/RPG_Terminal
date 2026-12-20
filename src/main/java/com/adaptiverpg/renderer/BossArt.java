package com.adaptiverpg.renderer;

/** One mirrored 20x16 boss per theme, shared by the dungeon map and the arena. */
public final class BossArt {
    private static final String[][] HALVES = {
        {".g...g....", "gog.gog..g", ".GgG.Gg.go", "..gGgGgGgG", ".goGggggGG", "gGgGssssss", ".GG.sKKsss", ".G..sKyKss", "..g.ssssss", ".gG..swKKK", ".go..sssss", "..Gg..GGGG", "....GGyGGG", "...ssGGGGG", "..ss.GGyGG", ".....GGGGG"},
        {".w........", ".cw.......", ".Ccw...w..", "..Ccw..cw.", "..bCccCccc", ".w.bCccccc", ".cwbCKKccc", "..cbCcKoKc", "..bbCcccCC", ".w.bCcKKKK", ".cwbbwKwKw", "..cbbKKKKK", "...bbwKwKw", "..bbbbCccc", ".bbbbbbccc", "bbb..bbbbb"},
        {"ww........", "wWw.......", ".wW......r", "..Ww...rrr", "..WWw.rRRR", "...WWrRRRR", "....rRKKRR", "...rRRKyKR", "..rRRRRRRR", ".oRRRddddR", "oyoRdKddKd", "yorRRwddww", ".rRRRRRRRR", "rRRoRRoyoR", "rR..RRRoRR", "dd..dddddd"},
        {"..........", "m......m..", "Mm....mMm.", ".Mm..mmmmm", ".GMmG#####", "G#G##gg###", "G#g#gKKg##", "GG#g#KyK##", ".G##gg####", "..G#gwKwKw", ".gG#gKKKKK", "gg.G#gwKwK", "g..GG##ggg", "..gG#G#ggg", ".gg..G#G##", "gg...GG.GG"},
        {"......dddd", "....ddWWWW", "...dWWwwww", "..dWwwwwww", "..dWwKKKww", "..dWKKmKKw", "..dWwKKKww", "..dWwwwwwK", "...dWwwwww", "MM..dwKwKw", "Mm..dwKwKw", "MMd..dWWWW", ".MMMMdMMMM", "WdMmMMMmMM", "w.MMMMMMMM", "..MM.MMMMM"},
        {"....w.....", "...wmw...w", "...mMm..wm", "w..mMm..mm", "mw.MMm.mMm", "mMm.MmmMMm", ".mMmmmmmmm", "..mmmKKmmm", ".MmmmKcKmm", ".Mmmmmmmmm", "MMmmMKKKKK", "Mm.mMwwMMw", "M..mmmmmmm", "..MmmmcccM", ".MmmMmcccm", "MMm..MMmmm"},
        {"y.........", "yy.....y..", ".yY...yy.y", "..yY..yYyy", "...yYByyyy", "..BBbbbbbb", ".BbbbyKKbb", ".BbbbKcKbb", "BbbbbbbbbB", "Bb.BbwKKKK", "B..BbKKKKK", "yy.BbwKKwK", ".yyBBbbbbb", "..yBbbyybb", ".yBbbbbyyb", "yB.BB.BBBB"},
        {"M.........", "mM......M.", ".mM....Mm.", "..mM..MMMM", "M..mMMKKKK", "mM.MKKKKKK", ".mMKKccKKK", "..MKcwwcKK", ".MKKKccKKm", ".MKKKKKKKK", "MKKKcKcKcK", "MK.KKKKKKK", "M..MKcKcKc", "..MMKKKKKm", ".mM.MMmmMM", "mM...M..MM"}
    };
    private static final String[] NAMES = {"Ratu Medusa Pasir", "Hydra Es Purba", "Iblis Magma", "Raja Racun", "Penguasa Kubur", "Golem Kristal", "Naga Petir", "Dewa Hampa"};

    private BossArt() {}

    public static String name(int theme) { return NAMES[theme % NAMES.length]; }

    public static Sprite sprite(int theme) {
        String[] half = HALVES[theme % HALVES.length];
        String[] rows = new String[half.length];
        for (int i = 0; i < rows.length; i++) {
            rows[i] = half[i] + new StringBuilder(half[i]).reverse();
        }
        return new Sprite("boss" + theme, rows, ColorPalette.defaultSpritePalette(), '.');
    }

    /** Small version for the dungeon map. */
    public static void icon(PixelCanvas c, int theme, int ox, int oy) {
        Sprite s = sprite(theme);
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 12; x++) {
                int sx = x * s.getWidth() / 12;
                int sy = y * s.getHeight() / 10;
                if (!s.isTransparent(sx, sy)) {
                    c.set(ox + x, oy + y, PixelArt.symbolColor(s.getSymbolAt(sx, sy)));
                }
            }
        }
    }
}
