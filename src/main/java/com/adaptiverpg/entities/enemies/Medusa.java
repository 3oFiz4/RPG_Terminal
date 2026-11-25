package com.adaptiverpg.entities.enemies;

import com.adaptiverpg.ai.EnemyAI;
import com.adaptiverpg.entities.Enemy;

public final class Medusa extends Enemy {
    public Medusa() {
        super("medusa", "Medusa", "medusa", 165, 60, 19, 9, 13, 0.14, 120, 85,
            new EnemyAI.MythicBossPolicy(true, false, true), true, "Gorgon Queen of Petrification");
    }
}
