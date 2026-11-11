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
 * Registry-based factory allowing new enemies to be registered without modifying CombatEngine.
 */
public final class EnemyFactory {

    private final Map<String, Supplier<Enemy>> registry = new LinkedHashMap<>();

    public EnemyFactory() {
        register("goblin", Goblin::new);
        register("orc", Orc::new);
        register("skeleton", Skeleton::new);
    }

    public void register(String id, Supplier<Enemy> supplier) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(supplier);
        registry.put(id.toLowerCase(), supplier);
    }

    public Enemy create(String id) {
        Supplier<Enemy> supplier = registry.get(id.toLowerCase());
        if (supplier == null) {
            throw new IllegalArgumentException("Unknown enemy archetype: " + id);
        }
        return supplier.get();
    }

    public Enemy createRandom(Random random) {
        List<String> keys = new ArrayList<>(registry.keySet());
        if (keys.isEmpty()) {
            throw new IllegalStateException("No enemy archetypes registered.");
        }
        return create(keys.get(random.nextInt(keys.size())));
    }

    public List<String> getRegisteredIds() {
        return List.copyOf(registry.keySet());
    }
}
