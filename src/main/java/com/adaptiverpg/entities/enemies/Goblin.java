package com.adaptiverpg.entities.enemies;

import com.adaptiverpg.ai.EnemyAI;
import com.adaptiverpg.entities.Enemy;

/**
 * Fast, weak, and aggressive enemy archetype.
 */
public final class Goblin extends Enemy {
    public Goblin() {
        super(
            "goblin",
            "Goblin Scout",
            "goblin",
            58,
            15,
            12,
            3,
            16,
            0.16,
            30,
            18,
            new EnemyAI.GoblinPolicy()
        );
    }
}
