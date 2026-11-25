package com.adaptiverpg.entities.enemies;

import com.adaptiverpg.ai.EnemyAI;
import com.adaptiverpg.entities.Enemy;

public final class Hydra extends Enemy {
    public Hydra() {
        super("hydra", "Hydra", "hydra", 200, 45, 21, 10, 11, 0.12, 150, 110,
            new EnemyAI.MythicBossPolicy(false, true, true), true, "Nine-Headed Venom Serpent");
    }
}
