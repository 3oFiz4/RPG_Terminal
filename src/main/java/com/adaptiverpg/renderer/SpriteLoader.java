package com.adaptiverpg.renderer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Loads and caches reusable 2D sprites from classpath resources or in-memory definitions.
 */
public final class SpriteLoader {

    private final ColorPalette defaultPalette;
    private final Map<String, Sprite> cache = new HashMap<>();

    public SpriteLoader() {
        this(ColorPalette.defaultSpritePalette());
    }

    public SpriteLoader(ColorPalette defaultPalette) {
        this.defaultPalette = Objects.requireNonNull(defaultPalette);
    }

    public Sprite loadFromArray(String id, String[] rows) {
        return loadFromArray(id, rows, defaultPalette);
    }

    public Sprite loadFromArray(String id, String[] rows, ColorPalette palette) {
        Sprite sprite = new Sprite(id, rows, palette);
        cache.put(id, sprite);
        return sprite;
    }

    public Sprite loadFromResource(String id, String resourcePath) {
        if (cache.containsKey(id)) {
            return cache.get(id);
        }
        try (InputStream stream = SpriteLoader.class.getResourceAsStream(resourcePath)) {
            if (stream == null) {
                throw new IllegalArgumentException("Sprite resource not found: " + resourcePath);
            }
            List<String> lines = new ArrayList<>();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    lines.add(line);
                }
            }
            Sprite sprite = new Sprite(id, lines.toArray(new String[0]), defaultPalette);
            cache.put(id, sprite);
            return sprite;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read sprite resource: " + resourcePath, e);
        }
    }

    public Sprite getOrLoadBuiltIn(String id) {
        if (cache.containsKey(id)) {
            return cache.get(id);
        }
        String path = "/sprites/" + id.toLowerCase() + ".txt";
        if (SpriteLoader.class.getResource(path) != null) {
            return loadFromResource(id, path);
        }
        return loadFromArray(id, fallbackSpriteRows());
    }

    private static String[] fallbackSpriteRows() {
        return new String[]{
            "  wwww  ",
            " w    w ",
            " w oo w ",
            " w    w ",
            "  wwww  "
        };
    }
}
