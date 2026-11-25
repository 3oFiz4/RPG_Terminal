package com.adaptiverpg.entities.enemies;

import com.adaptiverpg.ai.EnemyAI;
import com.adaptiverpg.entities.Enemy;

public final class Chimera extends Enemy {
    public Chimera() {
        super("chimera", "Chimera", "chimera", 220, 50, 23, 11, 15, 0.18, 175, 130,
            new EnemyAI.MythicBossPolicy(true, true, false), true, "Flame Beast of Tartarus");
    }
}
