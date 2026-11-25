package com.adaptiverpg.entities.enemies;

import com.adaptiverpg.ai.EnemyAI;
import com.adaptiverpg.entities.Enemy;

public final class Cyclops extends Enemy {
    public Cyclops() {
        super("cyclops", "Cyclops", "cyclops", 250, 30, 26, 13, 9, 0.15, 210, 160,
            new EnemyAI.MythicBossPolicy(false, true, true), true, "Forgemaster Titan of Stone");
    }
}
