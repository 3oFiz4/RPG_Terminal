package com.adaptiverpg.ai;

import com.adaptiverpg.combat.CombatActionType;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Map;

/**
 * Tracks short-term player combat tendencies within an encounter so Enemy AI can
 * adapt tactically. Strictly separated from Bayesian player-skill estimation.
 */
public final class PlayerTendencyTracker {

    private static final int WINDOW_SIZE = 6;
    private final Deque<CombatActionType> recentActions = new ArrayDeque<>();
    private final Map<CombatActionType, Integer> totalCounts = new EnumMap<>(CombatActionType.class);
    private int consecutiveDefends;
    private int consecutiveSameAction;
    private CombatActionType lastAction;

    public void recordAction(CombatActionType action) {
        if (action == null) {
            return;
        }
        recentActions.addLast(action);
        if (recentActions.size() > WINDOW_SIZE) {
            recentActions.removeFirst();
        }
        totalCounts.merge(action, 1, Integer::sum);

        if (action == CombatActionType.DEFEND) {
            consecutiveDefends++;
        } else {
            consecutiveDefends = 0;
        }

        if (action == lastAction) {
            consecutiveSameAction++;
        } else {
            consecutiveSameAction = 1;
            lastAction = action;
        }
    }

    public double recentRatio(CombatActionType type) {
        if (recentActions.isEmpty()) {
            return 0.0;
        }
        long count = recentActions.stream().filter(a -> a == type).count();
        return (double) count / recentActions.size();
    }

    public int getConsecutiveDefends() { return consecutiveDefends; }
    public int getConsecutiveSameAction() { return consecutiveSameAction; }
    public CombatActionType getLastAction() { return lastAction; }
    public int getWindowCount() { return recentActions.size(); }

    public int getTotalCount(CombatActionType type) {
        return totalCounts.getOrDefault(type, 0);
    }

    public Map<CombatActionType, Integer> getTotalCounts() {
        return java.util.Collections.unmodifiableMap(totalCounts);
    }

    /**
     * Mengembalikan jenis aksi non-kabur yang paling sering dipakai pemain pada pertarungan ini.
     */
    public CombatActionType getDominantAction() {
        CombatActionType best = CombatActionType.ATTACK;
        int bestCount = -1;
        for (CombatActionType type : new CombatActionType[]{
            CombatActionType.ATTACK, CombatActionType.ABILITY, CombatActionType.DEFEND, CombatActionType.ITEM
        }) {
            int count = totalCounts.getOrDefault(type, 0);
            if (count > bestCount) {
                bestCount = count;
                best = type;
            }
        }
        return best;
    }

    public boolean isPredictable() {
        return consecutiveSameAction >= 3;
    }

    public void reset() {
        recentActions.clear();
        totalCounts.clear();
        consecutiveDefends = 0;
        consecutiveSameAction = 0;
        lastAction = null;
    }
}
