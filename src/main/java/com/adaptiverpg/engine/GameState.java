package com.adaptiverpg.engine;

import java.util.EnumSet;
import java.util.Set;

/**
 * Explicit game state machine preventing invalid transitions.
 */
public enum GameState {
    MAIN_MENU,
    EXPLORATION,
    COMBAT,
    INVENTORY,
    VICTORY,
    GAME_OVER;

    public Set<GameState> allowedTransitions() {
        return switch (this) {
            case MAIN_MENU -> EnumSet.of(EXPLORATION);
            case EXPLORATION -> EnumSet.of(COMBAT, INVENTORY, MAIN_MENU, VICTORY);
            case COMBAT -> EnumSet.of(EXPLORATION, VICTORY, GAME_OVER, MAIN_MENU);
            case INVENTORY -> EnumSet.of(EXPLORATION, COMBAT);
            case VICTORY -> EnumSet.of(EXPLORATION, MAIN_MENU);
            case GAME_OVER -> EnumSet.of(MAIN_MENU, EXPLORATION);
        };
    }

    public boolean canTransitionTo(GameState target) {
        return target != null && allowedTransitions().contains(target);
    }
}
