package com.adaptiverpg.entities.enemies;

import com.adaptiverpg.ai.EnemyAI;
import com.adaptiverpg.entities.Enemy;

/**
 * Slow, strong, and durable enemy archetype.
 */
public final class Orc extends Enemy {
    public Orc() {
        super(
            "orc",
            "Orc Brute",
            "orc",
            96,
            20,
            18,
            8,
            7,
            0.10,
            55,
            32,
            new EnemyAI.OrcPolicy()
        );
    }
}
