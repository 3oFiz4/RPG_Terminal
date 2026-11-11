package com.adaptiverpg.renderer;

import com.googlecode.lanterna.TextColor;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Maps sprite symbol characters and UI semantic roles to terminal colors.
 * Uses standard ANSI colors for maximum terminal compatibility.
 */
public final class ColorPalette {

    public static final TextColor BG_DEFAULT = TextColor.ANSI.BLACK;
    public static final TextColor FG_DEFAULT = TextColor.ANSI.WHITE;
    public static final TextColor BORDER = TextColor.ANSI.CYAN;
    public static final TextColor HIGHLIGHT = TextColor.ANSI.YELLOW_BRIGHT;
    public static final TextColor HP_HIGH = TextColor.ANSI.GREEN_BRIGHT;
    public static final TextColor HP_MID = TextColor.ANSI.YELLOW_BRIGHT;
    public static final TextColor HP_LOW = TextColor.ANSI.RED_BRIGHT;
    public static final TextColor MP_BAR = TextColor.ANSI.BLUE_BRIGHT;
    public static final TextColor BAR_EMPTY = TextColor.ANSI.BLACK_BRIGHT;
    public static final TextColor MUTED = TextColor.ANSI.WHITE;
    public static final TextColor DANGER = TextColor.ANSI.RED_BRIGHT;
    public static final TextColor SUCCESS = TextColor.ANSI.GREEN_BRIGHT;

    private final Map<Character, TextColor> symbolColors;
    private final TextColor fallbackColor;

    public ColorPalette(Map<Character, TextColor> symbolColors, TextColor fallbackColor) {
        this.symbolColors = Collections.unmodifiableMap(new HashMap<>(Objects.requireNonNull(symbolColors)));
        this.fallbackColor = Objects.requireNonNull(fallbackColor);
    }

    public TextColor colorFor(char symbol) {
        return symbolColors.getOrDefault(symbol, fallbackColor);
    }

    public boolean hasMapping(char symbol) {
        return symbolColors.containsKey(symbol);
    }

    public static ColorPalette defaultSpritePalette() {
        Map<Character, TextColor> map = new HashMap<>();
        map.put('#', TextColor.ANSI.GREEN);          // Goblin skin / foliage
        map.put('g', TextColor.ANSI.GREEN_BRIGHT);   // Light green highlights
        map.put('o', TextColor.ANSI.RED_BRIGHT);     // Eyes / danger accents
        map.put('O', TextColor.ANSI.GREEN);          // Orc hide
        map.put('d', TextColor.ANSI.BLACK_BRIGHT);   // Dark armor / shadow
        map.put('w', TextColor.ANSI.WHITE_BRIGHT);   // Bone / steel / highlights
        map.put('b', TextColor.ANSI.BLUE_BRIGHT);    // Hero tunic / magic
        map.put('c', TextColor.ANSI.CYAN_BRIGHT);    // Blade / frost / mana
        map.put('y', TextColor.ANSI.YELLOW_BRIGHT);  // Gold / crown / sparks
        map.put('r', TextColor.ANSI.RED);            // Cape / blood / crimson
        map.put('m', TextColor.ANSI.MAGENTA_BRIGHT); // Arcane glow
        map.put('s', TextColor.ANSI.YELLOW);         // Skin / leather
        return new ColorPalette(map, TextColor.ANSI.WHITE);
    }
}
