package com.adaptiverpg.entities.enemies;

import com.adaptiverpg.ai.EnemyAI;
import com.adaptiverpg.entities.Enemy;

public final class Cerberus extends Enemy {
    public Cerberus() {
        super("cerberus", "Cerberus", "cerberus", 150, 40, 18, 7, 14, 0.15, 100, 70,
            new EnemyAI.MythicBossPolicy(true, false, false), true, "Three-Headed Hound of the Gate");
    }
}
