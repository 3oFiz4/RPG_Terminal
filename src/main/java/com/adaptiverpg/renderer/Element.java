package com.adaptiverpg.renderer;

/** Attack element: colours used by projectiles and impact particles. */
public enum Element {
    NEUTRAL("SLASH", 0xFFFFFF, 0x9EEBFF, 0x2A4AA8),
    SAND("PASIR", 0xFFF0B0, 0xD9A84E, 0x8A5A22),
    FIRE("API", 0xFFF3A0, 0xFF8A1F, 0xC22E10),
    ICE("ES", 0xFFFFFF, 0x86E8FF, 0x2A78C8),
    POISON("RACUN", 0xE8FFB0, 0x84E030, 0x2F7A20),
    DARK("KEGELAPAN", 0xE8C8FF, 0x9A50E0, 0x35105A),
    CRYSTAL("KRISTAL", 0xFFFFFF, 0xFF7AD8, 0x8E2A90),
    THUNDER("PETIR", 0xFFFFFF, 0xFFE24A, 0xC08A10),
    VOID("HAMPA", 0xD0FFF8, 0x30E8C8, 0x35208A);

    public final String label;
    public final int hot;
    public final int mid;
    public final int cool;

    Element(String label, int hot, int mid, int cool) {
        this.label = label;
        this.hot = hot;
        this.mid = mid;
        this.cool = cool;
    }

    private static final Element[] STAGES = {SAND, ICE, FIRE, POISON, DARK, CRYSTAL, THUNDER, VOID};

    public static Element ofTheme(int theme) {
        return STAGES[theme % STAGES.length];
    }

    public static Element of(String skillId, String weaponId) {
        String id = skillId != null ? skillId : weaponId;
        return switch (id) {
            case "fireball", "dragon_slash", "meteor", "dragon_blade", "flame_katana", "god_sword" -> FIRE;
            case "ice_storm", "frost_spear", "frost_axe" -> ICE;
            case "keris" -> DARK;
            case "kujang" -> SAND;
            case "trident" -> ICE;
            case "magic_staff" -> CRYSTAL;
            case "dragon_claw" -> FIRE;
            case "iron_mace" -> NEUTRAL;
            case "ice_katana" -> ICE;
            case "thunder_katana" -> THUNDER;
            case "fire_bow" -> FIRE;
            case "thunder_axe" -> THUNDER;
            case "frost_hammer" -> ICE;
            case "poison_scythe" -> POISON;
            case "sand_scimitar", "war_hammer" -> SAND;
            case "elf_bow" -> POISON;
            case "shadow_dagger" -> DARK;
            case "venom_burst", "venom_fang" -> POISON;
            case "shadow_reaper", "shadow_scythe" -> DARK;
            case "crystal_rain", "crystal_lance" -> CRYSTAL;
            case "thunder_strike", "storm_blade" -> THUNDER;
            case "void_nova", "void_edge" -> VOID;
            default -> skillId != null ? of(null, weaponId) : NEUTRAL;
        };
    }
}
