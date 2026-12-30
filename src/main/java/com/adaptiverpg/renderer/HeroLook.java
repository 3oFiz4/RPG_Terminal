package com.adaptiverpg.renderer;

/** Tampilan hero sesuai perlengkapan: warna zirah mengikuti level, senjata mengikuti jenisnya. */
public final class HeroLook {

    public enum Style { SWORD, KATANA, SCIMITAR, AXE, SPEAR, HAMMER, BOW, DAGGER, SCYTHE,
        KERIS, KUJANG, TRIDENT, STAFF, CLAW, MACE }

    /** Kolom sprite tempat tubuh hero berpusat (sebelum diperbesar). */
    public static final int BODY_CENTER = 8;
    private static final int WIDTH = 22;
    private static final int GRIP_X = 12;

    private HeroLook() {}

    public static Style styleOf(String weaponId) {
        return switch (weaponId) {
            case "katana", "flame_katana" -> Style.KATANA;
            case "sand_scimitar" -> Style.SCIMITAR;
            case "frost_axe" -> Style.AXE;
            case "aegis_spear", "frost_spear", "crystal_lance" -> Style.SPEAR;
            case "war_hammer" -> Style.HAMMER;
            case "elf_bow" -> Style.BOW;
            case "shadow_dagger", "venom_fang", "mythril_fang" -> Style.DAGGER;
            case "shadow_scythe" -> Style.SCYTHE;
            case "keris" -> Style.KERIS;
            case "kujang" -> Style.KUJANG;
            case "trident" -> Style.TRIDENT;
            case "magic_staff" -> Style.STAFF;
            case "dragon_claw" -> Style.CLAW;
            case "iron_mace" -> Style.MACE;
            case "ice_katana", "thunder_katana" -> Style.KATANA;
            case "fire_bow" -> Style.BOW;
            case "thunder_axe" -> Style.AXE;
            case "frost_hammer" -> Style.HAMMER;
            case "poison_scythe" -> Style.SCYTHE;
            default -> Style.SWORD;
        };
    }

    public static int armorLevel(String armorId) {
        return switch (armorId) {
            case "knight_plate" -> 2;
            case "obsidian_mail", "minotaur_aegis" -> 3;
            default -> 1;
        };
    }

    /** Huruf warna terang dan gelap bilah senjata sesuai elemennya. */
    private static char[] blade(String weaponId) {
        return switch (Element.of(null, weaponId)) {
            case FIRE -> new char[] {'y', 'o'};
            case ICE -> new char[] {'c', 'C'};
            case POISON -> new char[] {'g', '#'};
            case DARK, VOID, CRYSTAL -> new char[] {'m', 'M'};
            case THUNDER -> new char[] {'w', 'y'};
            case SAND -> new char[] {'y', 'Y'};
            default -> new char[] {'w', 'W'};
        };
    }

    /** Gambar senjata: '1' bilah terang, '2' bilah gelap; kolom ke-1 baris ke-8 adalah genggaman. */
    private static String[] art(Style style) {
        return switch (style) {
            case SWORD -> new String[] {"", " 1", " 12", " 12", " 12", " 12", " 12", " 12", "yyyy", " Y", " y"};
            case KATANA -> new String[] {"        1", "       12", "      12", "      12", "     12", "    12",
                "   12", "  12", " yy", " r", "r"};
            case SCIMITAR -> new String[] {"", "    111", "   11112", "   1122", "  112", "  12", " 12", " 12",
                "yyy", " Y"};
            case AXE -> new String[] {"", "  11", " s111", " s1112", " s1112", " s112", " s2", " s", " s", " s", " s"};
            case SPEAR -> new String[] {"  1", " 111", " 121", "  2", "  y", "  s", "  s", "  s", " ss", " s", " s", " s", " s"};
            case HAMMER -> new String[] {"", "1111111", "1222221", "1222221", "1111111", "   s", "  s", "  s", " s", " s", " s"};
            case BOW -> new String[] {"", " Yw", "  Yw", "   Yw", "    Yw", "    Y w", "    Y w", "    Yw", " 111Y12",
                "   Yw", "  Yw", " Yw"};
            case DAGGER -> new String[] {"", "", "", "", "", "  1", " 11", " 12", "yyy", " Y"};
            case SCYTHE -> new String[] {"  1111", " 111111", "112  s1", "12   s", "1    s", "    s", "    s",
                "   s", " ss", " s", "s", "s"};
            case KERIS -> new String[] {"", " 1", "  1", " 12", "12", " 12", "  12", " 12", "yyyy", " Y", " YY"};
            case KUJANG -> new String[] {"", "   1", "  11", " 112", " 12", "1112", " 112", "  12", " yy", " Y", " y"};
            case TRIDENT -> new String[] {"1 1 1", "1 1 1", "12121", " 222", "  y", "  s", "  s", "  s", " ss",
                " s", " s", " s", " s"};
            case STAFF -> new String[] {"  11", " 1ww1", " 1w12", "  22", " y  y", "  yy", "  s", "  s", " ss",
                " s", " s", " s", " s"};
            case CLAW -> new String[] {"", "", "", "", "  1  1", " 1  1 1", " 1 1 1", " 11111", "22222", " 222"};
            case MACE -> new String[] {"", " w w w", "  111", " 11112", "w11122w", " 11222", "  222", " ws w",
                " s", " s", " y"};
        };
    }

    /** Gambar senjata saja (tanpa hero), dipangkas pas, untuk lencana Kodeks. */
    public static Sprite weaponIcon(String weaponId) {
        String[] weapon = art(styleOf(weaponId));
        int top = weapon.length, bottom = 0, left = WIDTH, right = 0;
        for (int y = 0; y < weapon.length; y++) {
            for (int x = 0; x < weapon[y].length(); x++) {
                if (weapon[y].charAt(x) != ' ') {
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                }
            }
        }
        char[] blade = blade(weaponId);
        String[] rows = new String[bottom - top + 1];
        for (int y = top; y <= bottom; y++) {
            StringBuilder row = new StringBuilder();
            for (int x = left; x <= right; x++) {
                char s = x < weapon[y].length() ? weapon[y].charAt(x) : ' ';
                row.append(s == '1' ? blade[0] : s == '2' ? blade[1] : s);
            }
            rows[y - top] = row.toString();
        }
        return new Sprite("weapon_icon", rows, ColorPalette.defaultSpritePalette(), ' ');
    }

    public static Sprite build(Sprite base, String weaponId, String armorId) {
        int level = armorLevel(armorId);
        int h = base.getHeight();
        char[][] px = new char[h][WIDTH];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < WIDTH; x++) {
                char s = x < base.getWidth() && !base.isTransparent(x, y) ? base.getSymbolAt(x, y) : ' ';
                // Buang pedang bawaan supaya bisa diganti senjata yang dipakai.
                if (y >= 2 && y <= 9 && (x >= 14 || (x == 13 && y >= 8))) {
                    s = ' ';
                }
                if (level == 2) {
                    s = s == 'b' ? 'W' : s == 'B' ? 'd' : s;
                } else if (level == 3) {
                    s = s == 'b' ? 'y' : s == 'B' ? 'Y' : s == 'c' ? 'o' : s;
                }
                px[y][x] = s;
            }
        }
        if (level >= 2) {
            char light = level == 2 ? 'w' : 'y';
            char dark = level == 2 ? 'd' : 'r';
            for (int x : new int[] {2, 3, 11, 12}) {
                px[7][x] = light;
                px[8][x] = dark;
            }
        }
        if (level == 3) {
            px[0][7] = 'r';
            px[0][8] = 'r';
            px[0][9] = 'r';
        }
        char[] blade = blade(weaponId);
        String[] weapon = art(styleOf(weaponId));
        for (int y = 0; y < weapon.length && y < h; y++) {
            for (int x = 0; x < weapon[y].length() && GRIP_X + x < WIDTH; x++) {
                char s = weapon[y].charAt(x);
                if (s != ' ') {
                    px[y][GRIP_X + x] = s == '1' ? blade[0] : s == '2' ? blade[1] : s;
                }
            }
        }
        px[8][GRIP_X + 1] = 's';
        String[] rows = new String[h];
        for (int y = 0; y < h; y++) {
            rows[y] = new String(px[y]);
        }
        return new Sprite("hero_gear", rows, ColorPalette.defaultSpritePalette(), ' ');
    }
}
