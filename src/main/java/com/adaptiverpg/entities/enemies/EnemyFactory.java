package com.adaptiverpg.entities.enemies;

import com.adaptiverpg.entities.Enemy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.function.Supplier;

/**
 * Registry-based factory for standard monsters and Mythical Bosses.
 */
public final class EnemyFactory {

    private final Map<String, Supplier<Enemy>> regularRegistry = new LinkedHashMap<>();
    private final Map<String, Supplier<Enemy>> bossRegistry = new LinkedHashMap<>();

    public EnemyFactory() {
        register("goblin", Goblin::new);
        register("orc", Orc::new);
        register("skeleton", Skeleton::new);

        registerBoss("cerberus", Cerberus::new);
        registerBoss("medusa", Medusa::new);
        registerBoss("hydra", Hydra::new);
        registerBoss("chimera", Chimera::new);
        registerBoss("cyclops", Cyclops::new);
        registerBoss("minotaur", Minotaur::new);
    }

    public void register(String id, Supplier<Enemy> supplier) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(supplier);
        regularRegistry.put(id.toLowerCase(), supplier);
    }

    public void registerBoss(String id, Supplier<Enemy> supplier) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(supplier);
        bossRegistry.put(id.toLowerCase(), supplier);
    }

    public Enemy create(String id) {
        String key = id.toLowerCase();
        Supplier<Enemy> supplier = regularRegistry.getOrDefault(key, bossRegistry.get(key));
        if (supplier == null) {
            throw new IllegalArgumentException("Unknown enemy archetype: " + id);
        }
        return supplier.get();
    }

    public Enemy createBoss(String id) {
        Supplier<Enemy> supplier = bossRegistry.get(id.toLowerCase());
        if (supplier == null) {
            throw new IllegalArgumentException("Unknown boss archetype: " + id);
        }
        return supplier.get();
    }

    public Enemy createRandom(Random random) {
        List<String> keys = new ArrayList<>(regularRegistry.keySet());
        if (keys.isEmpty()) {
            throw new IllegalStateException("No enemy archetypes registered.");
        }
        return create(keys.get(random.nextInt(keys.size())));
    }

    public List<String> getRegisteredIds() {
        return List.copyOf(regularRegistry.keySet());
    }

    public List<String> getBossIds() {
        return List.copyOf(bossRegistry.keySet());
    }
}
