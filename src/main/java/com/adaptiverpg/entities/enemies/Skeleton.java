package com.adaptiverpg.entities.enemies;

import com.adaptiverpg.ai.EnemyAI;
import com.adaptiverpg.entities.Enemy;

/**
 * Moderate-stat enemy archetype favoring defensive play and counterplay.
 */
public final class Skeleton extends Enemy {
    public Skeleton() {
        super(
            "skeleton",
            "Skeleton Warden",
            "skeleton",
            76,
            25,
            14,
            7,
            11,
            0.12,
            42,
            24,
            new EnemyAI.SkeletonPolicy()
        );
    }
}
