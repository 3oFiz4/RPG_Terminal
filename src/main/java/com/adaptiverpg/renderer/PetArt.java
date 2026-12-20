package com.adaptiverpg.renderer;

/** 20x16 front-facing pet sprites; only the left half is stored and then mirrored. */
public final class PetArt {
    private static final String[][] HALVES = {
        {"ww........", "wcw......w", ".wcw....wc", ".bwcw..wcc", "bbbwcCccCc", "bBbbCccccc", "bBBbCcoKcc", ".bBbCccccC", ".bBbCCcccc", "..bbCcCKKC", "...bCcwKwK", "....CcKKKK", "....CCwKwK", ".....CCccc", "......CwwC", ".......CC."},
        {"YY........", "yrY......Y", ".yrY....Yr", ".RyrY..Yrr", "RRRyrrrrrr", "RoRRrrrrrr", "RooRrryKrr", ".RoRrrrrrR", ".RoRRRrrrr", "..RRrrRKKR", "...RrrwKwK", "....rrKyyK", "....RRwKwK", ".....RRrrr", "......RyyR", ".......RR."},
        {"y.........", "Yy.......y", "rYy.....yY", "orYy...yYr", ".orYy..yYY", ".rorYyyyyy", "..orYyyKyy", "..rorYyyyY", "...orYyyYo", "....rYyyyo", ".....Yyyyy", "......rYyy", ".....roYrY", "....ro.rYo", "...ro..or.", "..r....o.."},
        {"..........", ".yy.......", ".ymy......", ".yyyy.....", "..yyyyyyyy", "..yKyyyKyy", ".yyKKyyyKy", ".yyyyyyyyy", "yKyycKyyyy", "yyyyyccyyy", ".KKyywwwwK", "..yywwwKKK", "..ywKwwwwo", "...wKKKKKK", "....wKwwKw", ".....wwwww"},
        {"..........", ".d........", ".dd.......", ".dMd......", ".dMMd..ddd", ".ddMdddddd", "..dddddWdd", ".ddMmddddd", "ddddmmddWd", "dWddddddWd", ".dWWddddWW", "..ddWWdWKK", "...dWwwWKK", "....wKwwww", "....dwKKKK", ".....dwwdd"},
        {"..........", ".......GGG", ".....GG###", "...GG##ggg", "..G##gg##g", ".G#gg#oK#g", ".G#g##oo##", ".G#gg#####", ".G##gg#wKK", "..G##g#wKK", "...G##gwyy", "....G#g.mm", ".....G#gm.", "...GGG#ggg", "..G###gggg", "...GGGGGGG"}
    };

    private PetArt() {}

    public static Sprite sprite(int index) {
        String[] rows = new String[HALVES[index].length];
        for (int i = 0; i < rows.length; i++) {
            String half = HALVES[index][i];
            rows[i] = half + new StringBuilder(half).reverse();
        }
        return new Sprite("pet" + index, rows, ColorPalette.defaultSpritePalette(), '.');
    }
}
