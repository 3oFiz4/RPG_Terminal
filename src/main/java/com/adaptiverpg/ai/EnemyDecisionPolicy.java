package com.adaptiverpg.ai;

import com.adaptiverpg.entities.Enemy;
import com.adaptiverpg.entities.Player;

import java.util.Random;

/**
 * Strategy interface for extensible enemy decision-making.
 * Implementations decide how an enemy responds to combat state and player tendencies.
 */
public interface EnemyDecisionPolicy {

    EnemyIntent decide(
        Enemy self,
        Player target,
        PlayerTendencyTracker tendencies,
        double aggression,
        double decisionQuality,
        Random random
    );
}
