package com.adaptiverpg.renderer;

/**
 * Supported terminal rendering modes for pixel-style character graphics.
 */
public enum RenderMode {
    /** Uses two terminal columns per visual pixel with background colors. */
    COLORED_BLOCKS("Colored Blocks (2-col)"),
    /** Uses Unicode upper/lower half-block characters for compact vertical density. */
    HALF_BLOCKS("Unicode Half-Blocks"),
    /** Plain ASCII fallback for minimal or monochrome terminals. */
    PLAIN_ASCII("Plain ASCII Fallback");

    private final String displayName;

    RenderMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public RenderMode next() {
        RenderMode[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }
}
