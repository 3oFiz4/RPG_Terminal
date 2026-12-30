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

    public static final TextColor BG_DEFAULT = new TextColor.RGB(24, 19, 33);
    public static final TextColor FG_DEFAULT = new TextColor.RGB(232, 222, 200);
    public static final TextColor BORDER = new TextColor.RGB(158, 112, 64);
    public static final TextColor HIGHLIGHT = new TextColor.RGB(250, 210, 105);
    public static final TextColor HP_HIGH = TextColor.ANSI.GREEN_BRIGHT;
    public static final TextColor HP_MID = TextColor.ANSI.YELLOW_BRIGHT;
    public static final TextColor HP_LOW = TextColor.ANSI.RED_BRIGHT;
    public static final TextColor MP_BAR = TextColor.ANSI.BLUE_BRIGHT;
    public static final TextColor BAR_EMPTY = new TextColor.RGB(58, 49, 66);
    public static final TextColor MUTED = new TextColor.RGB(184, 170, 148);
    public static final TextColor DANGER = TextColor.ANSI.RED_BRIGHT;
    public static final TextColor SUCCESS = TextColor.ANSI.GREEN_BRIGHT;
    public static final TextColor GRASS_DARK = TextColor.ANSI.GREEN;
    public static final TextColor GRASS_BRIGHT = TextColor.ANSI.GREEN_BRIGHT;
    public static final TextColor SKY_NIGHT = TextColor.ANSI.BLUE;
    public static final TextColor STONE_DARK = TextColor.ANSI.BLACK_BRIGHT;
    public static final TextColor ARCANE = TextColor.ANSI.MAGENTA_BRIGHT;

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
        map.put('G', TextColor.ANSI.GREEN);          // Deep forest green shading
        map.put('o', TextColor.ANSI.RED_BRIGHT);     // Eyes / danger accents
        map.put('O', TextColor.ANSI.GREEN);          // Orc hide
        map.put('d', TextColor.ANSI.BLACK_BRIGHT);   // Dark armor / shadow
        map.put('K', TextColor.ANSI.BLACK);          // Deep outline / pupils
        map.put('w', TextColor.ANSI.WHITE_BRIGHT);   // Bone / steel / highlights
        map.put('W', TextColor.ANSI.WHITE);          // Light grey / silver / bone shade
        map.put('b', TextColor.ANSI.BLUE_BRIGHT);    // Hero tunic / magic
        map.put('B', TextColor.ANSI.BLUE);           // Deep royal blue armor shade
        map.put('c', TextColor.ANSI.CYAN_BRIGHT);    // Glowing blade / frost / mana
        map.put('C', TextColor.ANSI.CYAN);           // Steel blade / aura shade
        map.put('y', TextColor.ANSI.YELLOW_BRIGHT);  // Gold / crown / sparks
        map.put('Y', TextColor.ANSI.YELLOW);         // Warm amber / leather / bronze
        map.put('r', TextColor.ANSI.RED);            // Cape / crimson
        map.put('R', TextColor.ANSI.RED);            // Deep crimson shadow
        map.put('m', TextColor.ANSI.MAGENTA_BRIGHT); // Arcane glow
        map.put('M', TextColor.ANSI.MAGENTA);        // Dark purple cloak / shadow
        map.put('s', TextColor.ANSI.YELLOW);         // Skin / leather
        return new ColorPalette(map, TextColor.ANSI.WHITE);
    }
}
