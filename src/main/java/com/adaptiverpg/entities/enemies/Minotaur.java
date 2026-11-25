package com.adaptiverpg.entities.enemies;

import com.adaptiverpg.ai.EnemyAI;
import com.adaptiverpg.entities.Enemy;

public final class Minotaur extends Enemy {
    public Minotaur() {
        super("minotaur", "Minotaur", "minotaur", 340, 60, 30, 15, 14, 0.20, 500, 400,
            new EnemyAI.MythicBossPolicy(true, true, true), true, "FINAL BOSS: Lord of the Labyrinth");
    }
}
